# Module 3 - AI and RAG Answer Generation

**Contributor**: Suyash Tiwari (`Suyash-codess`)  
**Branch**: `feature/module-3-rag-ai`  
**Active Maven Root**: `backend/` (also mirrored in `backend/Embedding-and-Vector-Database/`)

## Implemented & Refined Module 3 Components

- **PromptTemplate, External Templates & Sanitization**:
  - `src/main/resources/prompts/rag-qa.st` — Grounded single-turn QA prompt with prompt-injection defense and conflict reporting rules.
  - `src/main/resources/prompts/rag-structured.st` — Schema-enforced structured JSON prompt using Spring AI `{format}` instructions.
  - `src/main/resources/prompts/rag-followup.st` — Multi-turn follow-up prompt that uses conversation history strictly for reference disambiguation.
  - `rag/RagPromptSanitizer.java` — Neutralizes embedded prompt-injection delimiters, strips control characters, and normalizes whitespace.
  - `rag/RagPromptTemplateService.java` — `PromptTemplate` builder with evidence deduplication, blank-document filtering, `[S1]`/`[S2]` source tagging, `chunkIndex` + `relevanceScore` metadata extraction, and `createFollowupPrompt`.
- **ChatClient, Structured Output, Grounding & Scoring**:
  - `rag/StructuredRagPayload.java` — JSON schema record for Spring AI `BeanOutputConverter`.
  - `rag/StructuredRagOutputParser.java` — Wraps `BeanOutputConverter<StructuredRagPayload>` with UTF-8 BOM stripping, markdown code-fence removal, trailing-comma repair, prose-wrapped JSON extraction, abstention detection, and cited-source filtering.
  - `rag/RagAnswerGroundingChecker.java` — Reconciles model `foundInContext` flags against abstention wording so ungrounded replies never report as grounded.
  - `rag/RagAnswerConfidenceEvaluator.java` — Bounds confidence scores to `[0.0, 1.0]` with 4-decimal rounding and penalizes `MISSING_CITATIONS`, `UNKNOWN_SOURCE`, `MALFORMED_CITATION`, and `INVALID_CITATIONS` responses.
  - `rag/CitationIntegrityService.java` & `rag/CitationIntegrity.java` — Post-generation validation of inline `[S1]`/`[S2]` source references.
  - `rag/StructuredRagResponse.java` & `rag/StructuredCitation.java` — Immutable Java Record POJOs with citation metadata (`chunkIndex`, `relevanceScore`).
  - `rag/ExplicitContextChunk.java` — DTO enabling standalone RAG generation from caller-supplied chunks (`toDocument`).
  - `rag/RagGenerationAudit.java` — Lightweight observability record logging mode, retrieved count, citation status, confidence, and latency without exposing sensitive content.
  - `service/RagService.java` — Orchestrates `askQuestion`, `askStructured`, `askWithExplicitContext`, `validateCitations`, and `streamQuestion` (with `citations`, `token`, `integrity`, and `done` SSE events).
- **REST Endpoints (`controller/RagController.java`)**:
  - `POST /api/rag/ask` — Grounded RAG answer (`RagResponse`)
  - `POST /api/rag/structured` — Structured Java Record response with verified citations and integrity status (`StructuredRagResponse`)
  - `POST /api/rag/ask-with-context` — Grounded structured generation over explicit `contextChunks` (`StructuredRagResponse`)
  - `POST /api/rag/validate-citations` — Standalone citation integrity verification (`CitationIntegrity`)
  - `POST /api/rag/stream` — Real-time Server-Sent Events (`text/event-stream`) token streaming with pre-stream `citations` and post-stream `integrity` events
  - `GET /api/rag/capabilities` — Module 3 prompt templates, structured output schema, SSE events, and safeguards
  - `GET /api/rag/health` — Module 3 readiness and endpoint discovery metadata
- **Verified Tests (`109` passed, `0` failed, `0` errors, `0` skipped)**:
  - `rag/RagPromptTemplateServiceTest.java`
  - `rag/RagPromptSanitizerTest.java`
  - `rag/StructuredRagOutputParserTest.java`
  - `rag/RagAnswerGroundingCheckerTest.java`
  - `rag/RagAnswerConfidenceEvaluatorTest.java`
  - `rag/CitationIntegrityServiceTest.java`
  - `service/RagStructuredAndStreamingTest.java`
  - `controller/RagControllerStructuredAndStreamTest.java`
  - `controller/RagControllerMockMvcTest.java`
