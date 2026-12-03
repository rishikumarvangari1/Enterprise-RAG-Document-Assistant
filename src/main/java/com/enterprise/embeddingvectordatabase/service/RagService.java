package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.rag.RagResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class RagService {

    private static final Logger logger = LoggerFactory.getLogger(RagService.class);

    private static final int MAX_CONTEXT_CHUNKS = 20;
    private static final int MAX_CONTEXT_CHARS = 16000;

    private final VectorStoreService vectorStoreService;
    private final ChatModel chatModel;

    public RagService(VectorStoreService vectorStoreService, ChatModel chatModel) {
        this.vectorStoreService = vectorStoreService;
        this.chatModel = chatModel;
    }

    public RagResponse askQuestion(String question, int topK, double similarityThreshold) {
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("Question cannot be empty");
        }
        if (topK < 1 || topK > MAX_CONTEXT_CHUNKS) {
            throw new IllegalArgumentException("topK must be between 1 and " + MAX_CONTEXT_CHUNKS);
        }

        String trimmedQuestion = question.trim();
        List<Document> retrieved = vectorStoreService.searchSimilarText(
                trimmedQuestion, topK, similarityThreshold);

        if (retrieved.isEmpty()) {
            return new RagResponse(
                    true,
                    trimmedQuestion,
                    "No relevant document context was found to answer this question.",
                    0,
                    List.of()
            );
        }

        String context = buildBoundedContext(retrieved);
        String promptText = """
                You are an enterprise document assistant. Answer the user's question using ONLY the provided context.
                If the context does not contain enough information to answer, state clearly what is missing.

                Context:
                %s

                Question:
                %s
                """.formatted(context, trimmedQuestion);

        String answer;
        try {
            ChatResponse chatResponse = chatModel.call(new Prompt(promptText));
            answer = (chatResponse != null
                    && chatResponse.getResult() != null
                    && chatResponse.getResult().getOutput() != null)
                    ? chatResponse.getResult().getOutput().getText()
                    : null;
        } catch (RuntimeException exception) {
            logger.error("RAG chat completion failed: {}", exception.getMessage());
            throw new IllegalStateException("AI chat completion failed", exception);
        }

        if (answer == null || answer.isBlank()) {
            throw new IllegalStateException("AI chat model returned an empty response");
        }

        List<Map<String, Object>> sources = retrieved.stream()
                .map(doc -> Map.<String, Object>of(
                        "id", doc.getId() == null ? "" : doc.getId(),
                        "metadata", doc.getMetadata(),
                        "snippet", truncateSnippet(doc.getText())))
                .toList();

        return new RagResponse(
                true,
                trimmedQuestion,
                answer.trim(),
                retrieved.size(),
                sources
        );
    }

    private String buildBoundedContext(List<Document> documents) {
        String joined = documents.stream()
                .map(Document::getText)
                .filter(text -> text != null && !text.isBlank())
                .collect(Collectors.joining("\n\n---\n\n"));

        if (joined.length() > MAX_CONTEXT_CHARS) {
            return joined.substring(0, MAX_CONTEXT_CHARS);
        }
        return joined;
    }

    private String truncateSnippet(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= 200 ? text : text.substring(0, 200) + "...";
    }
}
