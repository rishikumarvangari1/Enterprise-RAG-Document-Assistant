# Module 3 - AI and RAG Answer Generation

**Contributor**: Suyash Tiwari  
**Branch**: `feature/module-3-rag-ai`  
**Primary Maven Source**: `backend/Embedding-and-Vector-Database/`

## Implemented & Refined Module 3 Components

- **PromptTemplate & External Templates**:
  - `src/main/resources/prompts/rag-qa.st` — Grounded single-turn QA prompt with prompt-injection defense and conflict reporting rules.
  - `src/main/resources/prompts/rag-structured.st` — Schema-enforced structured JSON prompt using Spring AI `{format}` instructions.
  - `src/main/resources/prompts/rag-followup.st` — Multi-turn follow-up prompt that uses conversation history strictly for reference disambiguation.
  - `rag/RagPromptTemplateService.java` — `PromptTemplate` builder with consistent blank-document filtering, `[S1]`/`[S2]` source tagging, `chunkIndex` + `relevanceScore` metadata extraction, and `createFollowupPrompt`.
- **ChatClient, Structured Output & Confidence Scoring**:
  - `rag/StructuredRagPayload.java` — JSON schema record for Spring AI `BeanOutputConverter`.
  - `rag/StructuredRagOutputParser.java` — Wraps `BeanOutputConverter<StructuredRagPayload>` with markdown code-fence stripping, prose-wrapped JSON recovery, abstention detection, and citation source filtering.
  - `rag/RagAnswerConfidenceEvaluator.java` — Bounds confidence scores to `[0.0, 1.0]` and penalizes `MISSING_CITATIONS`, `UNKNOWN_SOURCE`, and `MALFORMED_CITATION` responses.
  - `rag/StructuredRagResponse.java` & `rag/StructuredCitation.java` — Immutable Java Record POJOs with citation metadata (`chunkIndex`, `relevanceScore`).
  - `rag/ExplicitContextChunk.java` — DTO enabling standalone RAG generation from caller-supplied chunks (`toDocument`).
  - `rag/RagGenerationAudit.java` — Lightweight observability record logging mode, retrieved count, citation status, confidence, and latency without exposing sensitive content.
  - `service/RagService.java` — Orchestrates `askQuestion`, `askStructured`, `askWithExplicitContext`, and `streamQuestion` (with `citations`, `token`, `integrity`, and `done` SSE events).
- **REST Endpoints (`controller/RagController.java`)**:
  - `POST /api/rag/ask` — Grounded RAG answer (`RagResponse`)
  - `POST /api/rag/structured` — Structured Java Record response with verified citations and integrity status (`StructuredRagResponse`)
  - `POST /api/rag/ask-with-context` — Grounded structured generation over explicit `contextChunks` (`StructuredRagResponse`)
  - `POST /api/rag/stream` — Real-time Server-Sent Events (`text/event-stream`) token streaming with pre-stream `citations` and post-stream `integrity` events
  - `GET /api/rag/health` — Module 3 readiness and endpoint discovery metadata
- **Tests**:
  - `rag/RagPromptTemplateServiceTest.java`
  - `rag/StructuredRagOutputParserTest.java`
  - `rag/RagAnswerConfidenceEvaluatorTest.java`
  - `rag/CitationIntegrityServiceTest.java`
  - `service/RagStructuredAndStreamingTest.java`
  - `controller/RagControllerStructuredAndStreamTest.java`
