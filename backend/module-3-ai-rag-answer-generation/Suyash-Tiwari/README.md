# Module 3 - AI and RAG Answer Generation

**Contributor**: Suyash Tiwari  
**Branch**: `feature/module-3-rag-ai`  
**Primary Maven Source**: `backend/Embedding-and-Vector-Database/`

## Implemented Module 3 Components

- **PromptTemplate & External Templates**:
  - `src/main/resources/prompts/rag-qa.st`
  - `src/main/resources/prompts/rag-structured.st`
  - `rag/RagPromptTemplateService.java` (Spring AI `PromptTemplate` + `[S1]`, `[S2]` source tagging)
- **ChatClient & Structured Output Converter**:
  - `rag/StructuredRagPayload.java` (JSON schema record for `BeanOutputConverter`)
  - `rag/StructuredRagResponse.java` & `rag/StructuredCitation.java` (Java Record POJOs)
  - `service/RagService.java` (`askQuestion`, `askStructured` with `ChatClient` + `BeanOutputConverter` + `CitationIntegrityService`, and `streamQuestion` SSE streaming)
- **REST Endpoints (`controller/RagController.java`)**:
  - `POST /api/rag/ask` — Grounded RAG answer (`RagResponse`)
  - `POST /api/rag/structured` — Structured Java Record response with verified citations (`StructuredRagResponse`)
  - `POST /api/rag/stream` — Real-time Server-Sent Events (`text/event-stream`) token streaming with citations
- **Tests**:
  - `rag/RagPromptTemplateServiceTest.java`
  - `service/RagStructuredAndStreamingTest.java`
  - `controller/RagControllerStructuredAndStreamTest.java`
