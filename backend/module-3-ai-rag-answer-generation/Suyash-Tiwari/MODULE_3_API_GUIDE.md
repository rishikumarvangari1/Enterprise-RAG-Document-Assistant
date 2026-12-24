# Module 3 API & Verification Guide

All Module 3 endpoints are served under `/api/rag` by `RagController`.

## Endpoints

### 1. `GET /api/rag/health`
Returns Module 3 readiness and active endpoint paths.

```bash
curl -s http://localhost:8080/api/rag/health
```

### 2. `POST /api/rag/ask`
Standard grounded RAG answer with source snippets.

```bash
curl -X POST http://localhost:8080/api/rag/ask \
  -H "Content-Type: application/json" \
  -d '{
    "question": "What are the enterprise remote work core hours?",
    "topK": 5,
    "similarityThreshold": 0.4,
    "collectionId": 1,
    "context": "Previous question: What is the remote work policy?"
  }'
```

### 3. `POST /api/rag/structured`
Returns `StructuredRagResponse` mapped via Spring AI `BeanOutputConverter` + `StructuredRagOutputParser`, along with citation-aware `confidenceScore` and `CitationIntegrity` validation.

```bash
curl -X POST http://localhost:8080/api/rag/structured \
  -H "Content-Type: application/json" \
  -d '{
    "question": "How many medical leaves do interns receive?",
    "topK": 5,
    "similarityThreshold": 0.35
  }'
```

### 4. `POST /api/rag/ask-with-context`
Generates a `StructuredRagResponse` from explicit `contextChunks` without querying the vector store—ideal for standalone Module 3 testing or cross-module integration.

```bash
curl -X POST http://localhost:8080/api/rag/ask-with-context \
  -H "Content-Type: application/json" \
  -d '{
    "question": "What is the uptime SLA?",
    "contextChunks": [
      {
        "documentName": "sla-v2.pdf",
        "chunkIndex": 0,
        "content": "Enterprise tier guarantees 99.9% monthly uptime.",
        "similarityScore": 0.96
      }
    ]
  }'
```

### 5. `POST /api/rag/validate-citations`
Validates inline `[S1]`, `[S2]` source citations against available source IDs without calling an LLM.

```bash
curl -X POST http://localhost:8080/api/rag/validate-citations \
  -H "Content-Type: application/json" \
  -d '{
    "answer": "Enterprise tier guarantees 99.9% uptime [S1].",
    "availableSourceIds": ["S1"]
  }'
```

### 6. `GET /api/rag/capabilities`
Returns Module 3 prompt templates, structured output schema details, SSE event sequence, and active safeguards.

```bash
curl -s http://localhost:8080/api/rag/capabilities
```

### 7. `POST /api/rag/stream`
Streams real-time SSE events (`text/event-stream`):
1. `citations` — Initial retrieved source metadata (`[S1]`, `[S2]`, `chunkIndex`, `relevanceScore`)
2. `token` — Incremental answer chunks from `ChatClient.prompt(...).stream()`
3. `integrity` — Post-stream `CitationIntegrity` check over the complete generated answer
4. `done` — `"[DONE]"`

```bash
curl -N -X POST http://localhost:8080/api/rag/stream \
  -H "Content-Type: application/json" \
  -d '{
    "question": "Summarize incident escalation rules",
    "topK": 5,
    "context": "We were discussing Sev-1 outages."
  }'
```
