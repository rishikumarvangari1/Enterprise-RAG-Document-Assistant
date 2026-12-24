# Enterprise RAG Document Assistant

An enterprise-grade Retrieval-Augmented Generation (RAG) document assistant built with **Java 21, Spring Boot 4.2.0, Spring AI 2.1.0, PostgreSQL + pgvector, Ollama, and React 19 + Vite**.

## Project Structure

```text
Enterprise-RAG-Document-Assistant/
├── backend/
│   ├── pom.xml
│   ├── src/
│   │   ├── main/java/com/enterprise/embeddingvectordatabase/
│   │   ├── main/resources/db/migration/     # Flyway V1–V3
│   │   └── test/java/com/enterprise/embeddingvectordatabase/
│   ├── module-1-document-upload-processing/
│   ├── module-2-embeddings-vector-database/
│   ├── module-3-ai-rag-answer-generation/
│   ├── module-4-backend-data-access/
│   └── Embedding-and-Vector-Database/       # Historical reference module
├── frontend/
│   ├── package.json
│   └── src/
│       ├── pages/                           # Login, Dashboard, Upload, Search, Collections, Chat, Diagnostics
│       ├── components/
│       └── services/api.js
├── database/
├── project-resources/
├── .gitignore
├── CONTRIBUTING.md
└── README.md
```

## Module & Contributor Assignments

| Module | Responsibility | Contributor |
|---|---|---|
| Module 1 | Document Upload and Processing | Aniket Mote |
| Module 2 | Embeddings and Vector Database | Rishi Kumar Vangari |
| Module 3 | AI and RAG Answer Generation | Suyash Tiwari |
| Module 4 | Backend and Data Access | Manthan Domde |
| Module 5 | Frontend and Final Integration | Anshika Singhroul |

## Technology Stack

- **Backend:** Java 21, Spring Boot 4.2.0, Spring AI 2.1.0, Spring Security (JWT + RBAC), Maven
- **AI / Models:** Ollama (`nomic-embed-text:latest`, 768 dimensions; `llama3.2:latest`)
- **Database:** PostgreSQL / Neon with `pgvector` (HNSW & IVFFlat indexing), Flyway (`V1`–`V3`)
- **Frontend:** React 19, Vite 8, Axios, React Router 7, Lucide Icons
- **Testing & Quality:** JUnit 5, Mockito, Testcontainers (`pgvector/pgvector:pg17`), JaCoCo

## Key Backend Capabilities & Endpoints

- **Authentication:** `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/forgot-password`, `POST /api/auth/reset-password`
- **Documents (Module 1):** `POST /api/documents/upload` (PDF, TXT, MD, CSV, JSON, HTML with validation and configurable chunking)
- **Embeddings & Vectors (Module 2):**
  - `POST /api/embeddings/generate`, `POST /api/embeddings/batch`, `POST /api/embeddings/similarity` (`COSINE`, `EUCLIDEAN`, `DOT_PRODUCT`)
  - `GET /api/embeddings/info`, `GET /api/embeddings/stats`, `GET /api/embeddings/exists/{id}`, `GET /api/embeddings` (paginated)
  - `POST /api/embeddings/store`, `POST /api/embeddings/search`, `POST /api/embeddings/hybrid-search`, `POST /api/embeddings/check-duplicates`
  - Admin: `PUT /api/embeddings/{id}`, `PUT /api/embeddings/batch`, `DELETE /api/embeddings/{id}`, `DELETE /api/embeddings/collection/{collectionId}`, `POST /api/embeddings/delete-batch`, `POST /api/embeddings/cache/clear`
- **RAG & Retrieval (Module 3):** `POST /api/rag/ask` (hybrid search, MMR, reranking, semantic deduplication, citation integrity)
- **Collections & Admin (Module 4):** `/api/collections`, `GET /api/monitoring/health` (public), `/api/monitoring/diagnostics`, `/api/monitoring/embeddings`, `/api/monitoring/retrieval`, `/api/monitoring/vector-integrity`, `/api/monitoring/vector-index-performance`, `/api/monitoring/vector-admin/*` (ADMIN)

## Local Setup

### Prerequisites
- Java 21 & Maven 3.9+
- Node.js 20+ & npm
- PostgreSQL with `pgvector` (or Neon)
- Ollama with `nomic-embed-text:latest` and `llama3.2:latest`
- Docker (for Testcontainers integration tests)

### Environment Configuration
Copy `backend/.env.example` to `backend/.env` and configure required values (`DATABASE_URL_POOLED`, `DATABASE_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `OLLAMA_BASE_URL`). Never commit `.env` files or secrets.

### Backend Run & Test
```bash
cd backend
mvn test
mvn spring-boot:run
```

### Frontend Run & Build
```bash
cd frontend
npm install
npm run dev
npm run lint
npm run build
```

## Latest Verified Results

- **Backend tests:** 659 / 659 passed (including Docker `pgvector/pgvector:pg17`, Flyway V1–V3, and live Ollama `nomic-embed-text:latest` E2E test)
- **JaCoCo coverage:** Class **81/81 (100.00%)**, Method **465/466 (99.79%)**, Line **3,014/3,172 (95.02%)**, Instruction **13,105/13,763 (95.22%)**, Branch **1,341/1,605 (83.55%)**
- **Frontend:** `eslint .` (0 errors, 0 warnings) and `vite build` passed

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Use feature branches and pull requests, preserve existing contributor modules, and never commit secrets or build artifacts.
