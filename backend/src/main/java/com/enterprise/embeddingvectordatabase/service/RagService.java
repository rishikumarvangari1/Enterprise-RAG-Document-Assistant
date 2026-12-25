package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.collection.DocumentCollectionService;
import com.enterprise.embeddingvectordatabase.rag.CitationIntegrity;
import com.enterprise.embeddingvectordatabase.rag.CitationIntegrityService;
import com.enterprise.embeddingvectordatabase.rag.ExplicitContextChunk;
import com.enterprise.embeddingvectordatabase.rag.RagAnswerConfidenceEvaluator;
import com.enterprise.embeddingvectordatabase.rag.RagAnswerGroundingChecker;
import com.enterprise.embeddingvectordatabase.rag.RagGenerationAudit;
import com.enterprise.embeddingvectordatabase.rag.RagPromptTemplateService;
import com.enterprise.embeddingvectordatabase.rag.RagResponse;
import com.enterprise.embeddingvectordatabase.rag.StructuredCitation;
import com.enterprise.embeddingvectordatabase.rag.StructuredRagOutputParser;
import com.enterprise.embeddingvectordatabase.rag.StructuredRagPayload;
import com.enterprise.embeddingvectordatabase.rag.StructuredRagResponse;
import com.enterprise.embeddingvectordatabase.monitoring.RetrievalMetrics;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
public class RagService {

    private static final Logger logger =
            LoggerFactory.getLogger(RagService.class);

    private static final int MAX_CONTEXT_CHUNKS = 20;
    private static final int MAX_CONTEXT_CHARS = 16000;
    private static final int MAX_RERANK_CANDIDATES = 60;
    private static final String NO_CONTEXT_ANSWER =
            "No relevant document context was found to answer this question.";

    private final VectorStoreService vectorStoreService;
    private final ChatModel chatModel;
    private final DocumentCollectionService collectionService;
    private final RerankingService rerankingService;
    private final MmrRetrievalService mmrRetrievalService;
    private final SemanticDuplicateFilteringService semanticDuplicateFilteringService;
    private RetrievalMetrics retrievalMetrics;
    private CitationIntegrityService citationIntegrityService = new CitationIntegrityService();
    private RagPromptTemplateService promptTemplateService = new RagPromptTemplateService();
    private StructuredRagOutputParser structuredOutputParser = new StructuredRagOutputParser();
    private RagAnswerConfidenceEvaluator confidenceEvaluator = new RagAnswerConfidenceEvaluator();
    private RagAnswerGroundingChecker groundingChecker = new RagAnswerGroundingChecker();
    private ChatClient chatClient;

    @Value("${app.retrieval.semantic-deduplication.enabled:true}")
    private boolean semanticDeduplicationEnabled = true;

    @Value("${app.retrieval.semantic-deduplication.similarity-threshold:0.92}")
    private double semanticDuplicateThreshold = 0.92;
    @Value("${app.mmr.enabled:true}")
    private boolean mmrEnabled = true;
    @Value("${app.mmr.lambda:0.7}")
    private double mmrLambda = 0.7;

    @Value("${app.reranking.enabled:true}")
    private boolean rerankingEnabled = true;

    @Value("${app.retrieval.context-aware.enabled:true}")
    private boolean contextAwareEnabled = true;

    @Value("${app.retrieval.context-aware.max-context-chars:4000}")
    private int maximumConversationContextChars = 4000;

    @Autowired
    public RagService(
            VectorStoreService vectorStoreService,
            ChatModel chatModel,
            DocumentCollectionService collectionService,
            RerankingService rerankingService,
            MmrRetrievalService mmrRetrievalService,
            SemanticDuplicateFilteringService semanticDuplicateFilteringService,
            RetrievalMetrics retrievalMetrics,
            CitationIntegrityService citationIntegrityService) {

        this.vectorStoreService = vectorStoreService;
        this.chatModel = chatModel;
        this.collectionService = collectionService;
        this.rerankingService = rerankingService;
        this.mmrRetrievalService = mmrRetrievalService;
        this.semanticDuplicateFilteringService =
                semanticDuplicateFilteringService;
        this.retrievalMetrics = retrievalMetrics;
        this.citationIntegrityService = citationIntegrityService == null
                ? new CitationIntegrityService()
                : citationIntegrityService;
    }

    // Backward-compatible seven-argument constructor.
    public RagService(
            VectorStoreService vectorStoreService,
            ChatModel chatModel,
            DocumentCollectionService collectionService,
            RerankingService rerankingService,
            MmrRetrievalService mmrRetrievalService,
            SemanticDuplicateFilteringService semanticDuplicateFilteringService,
            RetrievalMetrics retrievalMetrics) {

        this(
                vectorStoreService,
                chatModel,
                collectionService,
                rerankingService,
                mmrRetrievalService,
                semanticDuplicateFilteringService,
                retrievalMetrics,
                new CitationIntegrityService());
    }
    // Backward-compatible six-argument constructor.
    public RagService(
            VectorStoreService vectorStoreService,
            ChatModel chatModel,
            DocumentCollectionService collectionService,
            RerankingService rerankingService,
            MmrRetrievalService mmrRetrievalService,
            SemanticDuplicateFilteringService semanticDuplicateFilteringService) {

        this(
                vectorStoreService,
                chatModel,
                collectionService,
                rerankingService,
                mmrRetrievalService,
                semanticDuplicateFilteringService,
                null
        );
    }

    // Backward-compatible constructor for existing five-argument callers.
    public RagService(
            VectorStoreService vectorStoreService,
            ChatModel chatModel,
            DocumentCollectionService collectionService,
            RerankingService rerankingService,
            MmrRetrievalService mmrRetrievalService) {

        this.vectorStoreService = vectorStoreService;
        this.chatModel = chatModel;
        this.collectionService = collectionService;
        this.rerankingService = rerankingService;
        this.mmrRetrievalService = mmrRetrievalService;
        this.semanticDuplicateFilteringService = null;
    }

    // Backward-compatible constructor for existing four-argument callers.
    public RagService(
            VectorStoreService vectorStoreService,
            ChatModel chatModel,
            DocumentCollectionService collectionService,
            RerankingService rerankingService) {

        this.vectorStoreService = vectorStoreService;
        this.chatModel = chatModel;
        this.collectionService = collectionService;
        this.rerankingService = rerankingService;
        this.mmrRetrievalService = null;
        this.semanticDuplicateFilteringService = null;
    }

    // Backward-compatible constructor for existing callers and tests.
    public RagService(
            VectorStoreService vectorStoreService,
            ChatModel chatModel,
            DocumentCollectionService collectionService) {

        this.vectorStoreService = vectorStoreService;
        this.chatModel = chatModel;
        this.collectionService = collectionService;
        this.rerankingService = null;
        this.mmrRetrievalService = null;
        this.semanticDuplicateFilteringService = null;
    }

    // Backward-compatible constructor for existing unit tests.
    public RagService(
            VectorStoreService vectorStoreService,
            ChatModel chatModel) {

        this.vectorStoreService = vectorStoreService;
        this.chatModel = chatModel;
        this.collectionService = null;
        this.rerankingService = null;
        this.mmrRetrievalService = null;
        this.semanticDuplicateFilteringService = null;
    }

    @Autowired(required = false)
    void setPromptTemplateService(RagPromptTemplateService promptTemplateService) {
        if (promptTemplateService != null) {
            this.promptTemplateService = promptTemplateService;
        }
    }

    @Autowired(required = false)
    void setChatClientBuilder(ChatClient.Builder chatClientBuilder) {
        if (chatClientBuilder != null) {
            this.chatClient = chatClientBuilder.build();
        }
    }

    @Autowired(required = false)
    void setStructuredOutputParser(StructuredRagOutputParser structuredOutputParser) {
        if (structuredOutputParser != null) {
            this.structuredOutputParser = structuredOutputParser;
        }
    }

    @Autowired(required = false)
    void setConfidenceEvaluator(RagAnswerConfidenceEvaluator confidenceEvaluator) {
        if (confidenceEvaluator != null) {
            this.confidenceEvaluator = confidenceEvaluator;
        }
    }

    @Autowired(required = false)
    void setGroundingChecker(RagAnswerGroundingChecker groundingChecker) {
        if (groundingChecker != null) {
            this.groundingChecker = groundingChecker;
        }
    }

    public RagResponse askQuestion(
            String question,
            int topK,
            double similarityThreshold) {

        return askQuestion(question, topK, similarityThreshold, null);
    }

    public RagResponse askQuestion(
            String question,
            int topK,
            double similarityThreshold,
            Long collectionId) {

        return askQuestion(question, topK, similarityThreshold, collectionId, null);
    }

    public RagResponse askQuestion(
            String question,
            int topK,
            double similarityThreshold,
            Long collectionId,
            String conversationContext) {

        RetrievalMetrics.Tracker tracker =
                retrievalMetrics == null
                        ? null
                        : retrievalMetrics.startRequest();

        try {
            RagResponse response = executeQuestion(
                    question,
                    topK,
                    similarityThreshold,
                    collectionId,
                    conversationContext,
                    tracker
            );

            if (tracker != null) {
                tracker.complete(true);
            }

            return response;

        } catch (RuntimeException exception) {
            if (tracker != null) {
                tracker.complete(false);
            }
            throw exception;
        }
    }

    public StructuredRagResponse askStructured(
            String question,
            int topK,
            double similarityThreshold) {

        return askStructured(question, topK, similarityThreshold, null, null);
    }

    public StructuredRagResponse askStructured(
            String question,
            int topK,
            double similarityThreshold,
            Long collectionId,
            String conversationContext) {

        RetrievalMetrics.Tracker tracker =
                retrievalMetrics == null
                        ? null
                        : retrievalMetrics.startRequest();

        try {
            StructuredRagResponse response = executeStructuredQuestion(
                    question,
                    topK,
                    similarityThreshold,
                    collectionId,
                    conversationContext,
                    tracker
            );

            if (tracker != null) {
                tracker.complete(true);
            }

            return response;

        } catch (RuntimeException exception) {
            if (tracker != null) {
                tracker.complete(false);
            }
            throw exception;
        }
    }

    public StructuredRagResponse askWithExplicitContext(
            String question,
            List<ExplicitContextChunk> chunks,
            String conversationContext) {

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("Question cannot be empty");
        }

        String trimmedQuestion = question.trim();
        if (chunks == null || chunks.isEmpty()) {
            return StructuredRagResponse.noContext(trimmedQuestion);
        }

        List<Document> explicitDocuments = new ArrayList<>();
        int index = 0;
        for (ExplicitContextChunk chunk : chunks) {
            if (chunk != null && chunk.hasContent()) {
                explicitDocuments.add(chunk.toDocument(++index));
                if (explicitDocuments.size() >= MAX_CONTEXT_CHUNKS) {
                    break;
                }
            }
        }

        if (explicitDocuments.isEmpty()) {
            return StructuredRagResponse.noContext(trimmedQuestion);
        }

        return generateStructuredFromDocuments(
                trimmedQuestion,
                explicitDocuments,
                buildBoundedConversationContext(conversationContext),
                null
        );
    }

    public CitationIntegrity validateCitations(String answer, List<String> availableSourceIds) {
        if (answer == null || answer.isBlank()) {
            throw new IllegalArgumentException("Answer text cannot be empty");
        }
        return citationIntegrityService.validate(
                answer,
                availableSourceIds == null ? List.of() : availableSourceIds);
    }

    public SseEmitter streamQuestion(
            String question,
            int topK,
            double similarityThreshold,
            Long collectionId,
            String conversationContext) {

        RetrievedContext retrievedContext = retrieveContextDocuments(
                question,
                topK,
                similarityThreshold,
                collectionId,
                conversationContext,
                null
        );

        SseEmitter emitter = new SseEmitter(120_000L);
        streamRetrievedContextToEmitter(emitter, retrievedContext);
        return emitter;
    }

    private void streamRetrievedContextToEmitter(
            SseEmitter emitter,
            RetrievedContext retrievedContext) {

        if (!retrievedContext.hasEvidence()) {
            sendSseEvent(emitter, "citations", Map.of(
                    "foundInContext", false,
                    "citations", List.of()
            ));
            sendSseEvent(emitter, "token", Map.of("text", NO_CONTEXT_ANSWER));
            sendSseEvent(emitter, "done", "[DONE]");
            emitter.complete();
            return;
        }

        List<StructuredCitation> citations =
                promptTemplateService.buildCitations(retrievedContext.documents());
        List<String> availableSourceIds =
                promptTemplateService.buildAvailableSourceIds(retrievedContext.documents());

        sendSseEvent(emitter, "citations", Map.of(
                "foundInContext", true,
                "citations", citations
        ));

        String taggedContext = promptTemplateService.formatTaggedContext(
                retrievedContext.documents(),
                MAX_CONTEXT_CHARS);

        String conversationContext = retrievedContext.boundedConversationContext();
        Prompt rawPrompt = (conversationContext != null && !conversationContext.isBlank())
                ? promptTemplateService.createFollowupPrompt(
                        retrievedContext.trimmedQuestion(),
                        taggedContext,
                        conversationContext)
                : promptTemplateService.createQaPrompt(
                        retrievedContext.trimmedQuestion(),
                        taggedContext,
                        conversationContext);
        Prompt prompt = ensurePromptOptions(rawPrompt);

        ChatClient client = resolveChatClient();
        StringBuilder streamedAnswer = new StringBuilder();
        try {
            Flux<String> tokenStream = client.prompt(prompt).stream().content();
            if (tokenStream == null) {
                String fallbackAnswer = client.prompt(prompt).call().content();
                String trimmedFallback = fallbackAnswer == null ? "" : fallbackAnswer.trim();
                if (!trimmedFallback.isEmpty()) {
                    sendSseEvent(emitter, "token", Map.of("text", trimmedFallback));
                }
                sendSseEvent(emitter, "integrity",
                        citationIntegrityService.validate(trimmedFallback, availableSourceIds));
                sendSseEvent(emitter, "done", "[DONE]");
                emitter.complete();
                return;
            }

            tokenStream.subscribe(
                    token -> {
                        if (token != null && !token.isEmpty()) {
                            streamedAnswer.append(token);
                            sendSseEvent(emitter, "token", Map.of("text", token));
                        }
                    },
                    error -> {
                        logger.error("RAG streaming failed (exceptionType={})",
                                error.getClass().getSimpleName());
                        sendSseEvent(emitter, "error", Map.of(
                                "message", "AI streaming completion failed"));
                        emitter.completeWithError(error);
                    },
                    () -> {
                        CitationIntegrity integrity = citationIntegrityService.validate(
                                streamedAnswer.toString().trim(),
                                availableSourceIds);
                        logger.debug("RAG generation audit: {}", RagGenerationAudit.of(
                                "STREAM",
                                retrievedContext.documents().size(),
                                integrity,
                                1.0,
                                0L).toLogSummary());
                        sendSseEvent(emitter, "integrity", integrity);
                        sendSseEvent(emitter, "done", "[DONE]");
                        emitter.complete();
                    }
            );
        } catch (RuntimeException exception) {
            logger.error("RAG streaming failed (exceptionType={})",
                    exception.getClass().getSimpleName());
            sendSseEvent(emitter, "error", Map.of("message", "AI chat completion failed"));
            emitter.completeWithError(exception);
        }
    }

    private void sendSseEvent(SseEmitter emitter, String eventName, Object data) {
        try {
            emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(data, MediaType.APPLICATION_JSON));
        } catch (IOException ioException) {
            logger.debug("Client disconnected during SSE event '{}'", eventName);
        }
    }

    private StructuredRagResponse executeStructuredQuestion(
            String question,
            int topK,
            double similarityThreshold,
            Long collectionId,
            String conversationContext,
            RetrievalMetrics.Tracker tracker) {

        RetrievedContext retrievedContext = retrieveContextDocuments(
                question,
                topK,
                similarityThreshold,
                collectionId,
                conversationContext,
                tracker
        );

        if (!retrievedContext.hasEvidence()) {
            return StructuredRagResponse.noContext(retrievedContext.trimmedQuestion());
        }

        return generateStructuredFromDocuments(
                retrievedContext.trimmedQuestion(),
                retrievedContext.documents(),
                retrievedContext.boundedConversationContext(),
                tracker
        );
    }

    private StructuredRagResponse generateStructuredFromDocuments(
            String trimmedQuestion,
            List<Document> retrieved,
            String boundedConversationContext,
            RetrievalMetrics.Tracker tracker) {

        String taggedContext = promptTemplateService.formatTaggedContext(retrieved, MAX_CONTEXT_CHARS);
        List<String> availableSourceIds = promptTemplateService.buildAvailableSourceIds(retrieved);
        List<StructuredCitation> allCitations = promptTemplateService.buildCitations(retrieved);

        Prompt structuredPrompt = ensurePromptOptions(promptTemplateService.createStructuredPrompt(
                trimmedQuestion,
                taggedContext,
                boundedConversationContext,
                structuredOutputParser.getFormatInstructions()));

        ChatClient client = resolveChatClient();
        String rawResponse;

        long chatGenerationStarted = System.nanoTime();
        try {
            rawResponse = client.prompt(structuredPrompt).call().content();
        } catch (RuntimeException exception) {
            logger.error(
                    "Structured RAG chat completion failed (exceptionType={})",
                    exception.getClass().getSimpleName());
            throw new IllegalStateException("AI chat completion failed", exception);
        } finally {
            if (tracker != null) {
                tracker.recordStage(
                        "chatGeneration",
                        System.nanoTime() - chatGenerationStarted,
                        retrieved.size(),
                        0
                );
            }
        }

        if (rawResponse == null || rawResponse.isBlank()) {
            throw new IllegalStateException("AI chat model returned an empty response");
        }

        StructuredRagPayload payload = structuredOutputParser.parse(rawResponse);
        if (payload != null && payload.answer() != null && !payload.answer().isBlank()) {
            String answer = payload.answer().trim();
            boolean foundInContext = groundingChecker.resolveFoundInContext(payload.foundInContext(), answer);
            CitationIntegrity integrity = citationIntegrityService.validate(answer, availableSourceIds);
            List<StructuredCitation> filteredCitations = structuredOutputParser.filterCitedSources(
                    allCitations,
                    payload.citedSourceIds(),
                    integrity.citedSourceIds());
            double boundedConfidence = confidenceEvaluator.evaluate(
                    payload.confidenceScore(),
                    foundInContext,
                    integrity);
            logger.debug("RAG generation audit: {}", RagGenerationAudit.of(
                    "STRUCTURED",
                    retrieved.size(),
                    integrity,
                    boundedConfidence,
                    System.nanoTime() - chatGenerationStarted).toLogSummary());

            return new StructuredRagResponse(
                    true,
                    trimmedQuestion,
                    answer,
                    foundInContext,
                    boundedConfidence,
                    retrieved.size(),
                    foundInContext ? filteredCitations : List.of(),
                    integrity,
                    Instant.now()
            );
        }

        String plainAnswer = rawResponse.trim();
        CitationIntegrity integrity = citationIntegrityService.validate(plainAnswer, availableSourceIds);
        boolean found = !groundingChecker.isAbstentionAnswer(plainAnswer);
        double fallbackConfidence = confidenceEvaluator.evaluate(0.85, found, integrity);

        return new StructuredRagResponse(
                true,
                trimmedQuestion,
                plainAnswer,
                found,
                fallbackConfidence,
                retrieved.size(),
                found ? allCitations : List.of(),
                integrity,
                Instant.now()
        );
    }

    private RagResponse executeQuestion(
            String question,
            int topK,
            double similarityThreshold,
            Long collectionId,
            String conversationContext,
            RetrievalMetrics.Tracker tracker) {

        RetrievedContext retrievedContext = retrieveContextDocuments(
                question,
                topK,
                similarityThreshold,
                collectionId,
                conversationContext,
                tracker
        );

        if (!retrievedContext.hasEvidence()) {
            return new RagResponse(
                    true,
                    retrievedContext.trimmedQuestion(),
                    NO_CONTEXT_ANSWER,
                    0,
                    List.of());
        }

        List<Document> retrieved = retrievedContext.documents();
        String context = retrievedContext.contextText();
        String citationLabelHeader = buildCitationLabelHeader(retrieved);
        String promptContext = citationLabelHeader.isBlank()
                ? context
                : citationLabelHeader + "\n\n" + context;

        Prompt prompt = promptTemplateService.createQaPrompt(
                retrievedContext.trimmedQuestion(),
                promptContext,
                retrievedContext.boundedConversationContext());

        String answer;

        long chatGenerationStarted = System.nanoTime();
        try {
            ChatResponse chatResponse = chatModel.call(prompt);

            answer = (chatResponse != null
                    && chatResponse.getResult() != null
                    && chatResponse.getResult().getOutput() != null)
                    ? chatResponse.getResult().getOutput().getText()
                    : null;

        } catch (RuntimeException exception) {
            logger.error(
                    "RAG chat completion failed (exceptionType={})",
                    exception.getClass().getSimpleName());

            throw new IllegalStateException(
                    "AI chat completion failed",
                    exception);
        } finally {
            if (tracker != null) {
                tracker.recordStage(
                        "chatGeneration",
                        System.nanoTime() - chatGenerationStarted,
                        retrieved.size(),
                        0
                );
            }
        }

        if (answer == null || answer.isBlank()) {
            throw new IllegalStateException(
                    "AI chat model returned an empty response");
        }

        List<Integer> citedDocumentIndexes = IntStream.range(0, retrieved.size())
                .filter(index -> citationLabelHeader.contains("[S" + (index + 1) + "]"))
                .boxed()
                .toList();

        List<String> availableSourceIds = citedDocumentIndexes.stream()
                .map(index -> "S" + (index + 1))
                .toList();

        List<Map<String, Object>> sources = citedDocumentIndexes.stream()
                .map(index -> {
                    Document doc = retrieved.get(index);
                    return Map.<String, Object>of(
                            "citationId", "S" + (index + 1),
                            "id", doc.getId() == null ? "" : doc.getId(),
                            "metadata", doc.getMetadata(),
                            "snippet", truncateSnippet(doc.getText()));
                })
                .toList();

        CitationIntegrity citationIntegrity =
                citationIntegrityService.validate(answer.trim(), availableSourceIds);

        return new RagResponse(
                true,
                retrievedContext.trimmedQuestion(),
                answer.trim(),
                sources.size(),
                sources,
                citationIntegrity);
    }

    protected ChatClient resolveChatClient() {
        if (this.chatClient != null) {
            return this.chatClient;
        }
        if (this.chatModel == null) {
            throw new IllegalStateException("ChatModel is not configured");
        }
        this.chatClient = ChatClient.create(this.chatModel);
        return this.chatClient;
    }

    protected Prompt ensurePromptOptions(Prompt prompt) {
        if (prompt.getOptions() == null && chatModel != null && chatModel.getOptions() == null) {
            return new Prompt(prompt.getInstructions(), ChatOptions.builder().build());
        }
        return prompt;
    }

    private RetrievedContext retrieveContextDocuments(
            String question,
            int topK,
            double similarityThreshold,
            Long collectionId,
            String conversationContext,
            RetrievalMetrics.Tracker tracker) {

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("Question cannot be empty");
        }

        if (topK < 1 || topK > MAX_CONTEXT_CHUNKS) {
            throw new IllegalArgumentException(
                    "topK must be between 1 and " + MAX_CONTEXT_CHUNKS);
        }

        String trimmedQuestion = question.trim();

        String boundedConversationContext =
                buildBoundedConversationContext(conversationContext);

        String retrievalQuery = boundedConversationContext.isBlank()
                ? trimmedQuestion
                : "Conversation context:\n"
                        + boundedConversationContext
                        + "\nCurrent question:\n"
                        + trimmedQuestion;

        boolean mmrActive =
                mmrRetrievalService != null && mmrEnabled;

        boolean rerankingActive =
                rerankingService != null && rerankingEnabled;

        boolean semanticDeduplicationActive =
                semanticDuplicateFilteringService != null
                        && semanticDeduplicationEnabled;

        int candidateK = mmrActive
                || rerankingActive
                || semanticDeduplicationActive
                ? Math.min(MAX_RERANK_CANDIDATES, topK * 3)
                : topK;

        List<Document> candidates;
        long vectorSearchStarted = System.nanoTime();

        if (collectionId == null) {
            candidates = vectorStoreService.searchSimilarText(
                    retrievalQuery,
                    candidateK,
                    similarityThreshold);
        } else {
            if (collectionId <= 0) {
                throw new IllegalArgumentException(
                        "Collection ID must be a positive number");
            }

            if (collectionService == null) {
                throw new IllegalStateException(
                        "Collection service is not configured");
            }

            collectionService.findById(collectionId);

            candidates = vectorStoreService.searchSimilarText(
                    retrievalQuery,
                    candidateK,
                    collectionId,
                    similarityThreshold);
        }

        if (tracker != null) {
            tracker.recordStage("vectorSearch",
                    System.nanoTime() - vectorSearchStarted,
                    0,
                    candidates.size());
        }

        if (candidates.isEmpty()) {
            return new RetrievedContext(trimmedQuestion, boundedConversationContext, List.of(), "");
        }

        List<Document> retrievalCandidates = candidates;
        long dedupStarted = System.nanoTime();

        if (semanticDeduplicationActive && candidates.size() > 1) {
            try {
                retrievalCandidates =
                        semanticDuplicateFilteringService.filterDuplicates(
                                candidates,
                                semanticDuplicateThreshold
                        );

                logger.info(
                        "Semantic duplicate filtering retained {} of {} candidates",
                        retrievalCandidates.size(),
                        candidates.size()
                );

            } catch (RuntimeException exception) {
                logger.warn(
                        "Semantic duplicate filtering failed; retaining original candidates (exceptionType={})",
                        exception.getClass().getSimpleName()
                );

                retrievalCandidates = candidates;
            }
        }

        if (tracker != null) {
            tracker.recordStage("semanticDeduplication",
                    System.nanoTime() - dedupStarted,
                    candidates.size(),
                    retrievalCandidates.size());
        }

        int beforeMmr = retrievalCandidates.size();
        long mmrStarted = System.nanoTime();

        if (mmrActive && retrievalCandidates.size() > topK) {
            try {
                retrievalCandidates =
                        mmrRetrievalService.selectDiversified(
                                retrievalQuery,
                                retrievalCandidates,
                                topK,
                                mmrLambda
                        );
            } catch (RuntimeException exception) {
                logger.warn(
                        "MMR retrieval failed; falling back to filtered candidate order (exceptionType={})",
                        exception.getClass().getSimpleName()
                );
            }
        }

        if (tracker != null) {
            tracker.recordStage("mmr",
                    System.nanoTime() - mmrStarted,
                    beforeMmr,
                    retrievalCandidates.size());
        }

        int beforeReranking = retrievalCandidates.size();
        long rerankingStarted = System.nanoTime();

        List<Document> retrieved = rerankingActive
                ? rerankingService.rerank(
                        retrievalQuery,
                        retrievalCandidates,
                        topK)
                : retrievalCandidates.stream().limit(topK).toList();

        if (tracker != null) {
            tracker.recordStage("reranking",
                    System.nanoTime() - rerankingStarted,
                    beforeReranking,
                    retrieved.size());
        }

        if (retrieved.isEmpty()) {
            return new RetrievedContext(trimmedQuestion, boundedConversationContext, List.of(), "");
        }

        String context = buildBoundedContext(retrieved);
        if (context.isBlank()) {
            return new RetrievedContext(trimmedQuestion, boundedConversationContext, List.of(), "");
        }

        return new RetrievedContext(trimmedQuestion, boundedConversationContext, retrieved, context);
    }

    private record RetrievedContext(
            String trimmedQuestion,
            String boundedConversationContext,
            List<Document> documents,
            String contextText
    ) {
        boolean hasEvidence() {
            return documents != null && !documents.isEmpty() && contextText != null && !contextText.isBlank();
        }
    }

    private String buildBoundedConversationContext(String conversationContext) {

        if (!contextAwareEnabled
                || conversationContext == null
                || conversationContext.isBlank()) {
            return "";
        }

        String normalized = conversationContext.trim();
        int maximumLength = Math.max(1, maximumConversationContextChars);

        if (normalized.length() > maximumLength) {
            logger.debug("Conversation context truncated from {} to {} characters",
                    normalized.length(), maximumLength);
            normalized = normalized.substring(0, maximumLength);
        }

        return normalized;
    }

    private String buildBoundedContext(List<Document> documents) {
        StringBuilder context = new StringBuilder();

        for (int index = 0; index < documents.size(); index++) {
            String documentText = documents.get(index).getText();
            if (documentText == null || documentText.isBlank()) {
                continue;
            }

            String section = (context.length() == 0 ? "" : "\n\n---\n\n")
                    + documentText;
            int remaining = MAX_CONTEXT_CHARS - context.length();

            if (remaining <= 0) {
                break;
            }

            context.append(section, 0, Math.min(section.length(), remaining));

            if (section.length() > remaining) {
                break;
            }
        }

        return context.toString();
    }

    private String buildCitationLabelHeader(List<Document> documents) {
        StringBuilder context = new StringBuilder();
        List<String> sourceLabels = new ArrayList<>();

        for (int index = 0; index < documents.size(); index++) {
            String documentText = documents.get(index).getText();
            if (documentText == null || documentText.isBlank()) {
                continue;
            }

            String section = (context.length() == 0 ? "" : "\n\n---\n\n")
                    + documentText;
            int remaining = MAX_CONTEXT_CHARS - context.length();

            if (remaining <= 0) {
                break;
            }

            context.append(section, 0, Math.min(section.length(), remaining));
            sourceLabels.add("[S" + (index + 1) + "]");

            if (section.length() > remaining) {
                break;
            }
        }

        return sourceLabels.isEmpty()
                ? ""
                : "Available citation labels: " + String.join(", ", sourceLabels);
    }

    private String truncateSnippet(String text) {

        if (text == null) {
            return "";
        }

        return text.length() <= 200
                ? text
                : text.substring(0, 200) + "...";
    }
}
