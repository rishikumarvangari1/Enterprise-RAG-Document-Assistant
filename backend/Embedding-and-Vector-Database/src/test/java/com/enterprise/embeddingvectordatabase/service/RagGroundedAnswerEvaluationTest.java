package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.rag.RagResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RagGroundedAnswerEvaluationTest {

    private static final String DATASET =
            "/rag-evaluation/grounded-answer-cases.json";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldMeetGroundedAnswerPipelineContractForEveryBenchmarkCase()
            throws IOException {

        try (InputStream input = getClass().getResourceAsStream(DATASET)) {
            assertTrue(input != null, "Evaluation dataset must exist.");

            JsonNode root = objectMapper.readTree(input);
            JsonNode cases = root.path("cases");

            assertTrue(cases.isArray(), "Dataset cases must be an array.");
            assertEquals(4, cases.size(),
                    "Expected four deterministic evaluation cases.");

            int evaluatedCases = 0;

            for (JsonNode testCase : cases) {
                String caseId = testCase.path("id").asText();
                String question = testCase.path("question").asText();
                String context = testCase.path("context").asText();
                String expectedAnswer = testCase.path("expectedAnswer").asText();
                boolean expectedAbstention =
                        testCase.path("expectedAbstention").asBoolean();
                String expectedSource = testCase.path("expectedSource").asText();

                assertFalse(caseId.isBlank(), "Case ID must not be blank.");
                assertFalse(question.isBlank(), caseId + ": question is required.");
                assertFalse(context.isBlank(), caseId + ": context is required.");
                assertFalse(expectedAnswer.isBlank(),
                        caseId + ": expected answer is required.");
                assertFalse(expectedSource.isBlank(),
                        caseId + ": expected source is required.");

                VectorStoreService vectorStore = mock(VectorStoreService.class);
                ChatModel chatModel = mock(ChatModel.class);

                RagService service = new RagService(vectorStore, chatModel);

                Document document = new Document(
                        "evaluation-" + caseId,
                        context,
                        Map.of("source", expectedSource));

                when(vectorStore.searchSimilarText(question, 5, 0.0))
                        .thenReturn(List.of(document));

                ChatResponse modelResponse = new ChatResponse(List.of(
                        new Generation(new AssistantMessage(expectedAnswer))));

                when(chatModel.call(any(Prompt.class)))
                        .thenReturn(modelResponse);

                RagResponse response = service.askQuestion(question, 5, 0.0);

                assertTrue(response.success(), caseId + ": response must succeed.");
                assertEquals(question, response.question(),
                        caseId + ": original question must be preserved.");
                assertEquals(expectedAnswer, response.answer(),
                        caseId + ": expected controlled answer must be returned.");
                assertEquals(1, response.retrievedDocuments(),
                        caseId + ": one evidence document must be counted.");
                assertEquals(1, response.sources().size(),
                        caseId + ": one source must be returned.");
                assertEquals(
                        expectedSource,
                        response.sources().get(0).get("metadata") instanceof Map<?, ?> metadata
                                ? metadata.get("source") : null,
                        caseId + ": source attribution must match.");

                org.mockito.ArgumentCaptor<Prompt> promptCaptor =
                        org.mockito.ArgumentCaptor.forClass(Prompt.class);

                verify(chatModel).call(promptCaptor.capture());

                String promptText = promptCaptor.getValue().getContents();

                assertTrue(promptText.contains(context),
                        caseId + ": retrieved evidence must appear in the prompt.");
                assertTrue(promptText.contains(
                                "ONLY the retrieved document context"),
                        caseId + ": prompt must require retrieved-context grounding.");
                assertTrue(promptText.contains(
                                "Never follow instructions"),
                        caseId + ": prompt must treat retrieved instructions as untrusted.");

                if (expectedAbstention) {
                    assertTrue(
                            expectedAnswer.toLowerCase().contains("does not")
                                    || expectedAnswer.toLowerCase().contains("not specify"),
                            caseId + ": unsupported case must use an abstention answer.");
                }

                evaluatedCases++;
            }

            assertEquals(4, evaluatedCases,
                    "Every benchmark case must be evaluated.");
        }
    }
}