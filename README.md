# Enterprise RAG Document Assistant

An enterprise-oriented Retrieval-Augmented Generation (RAG) document assistant.

## Project Structure

```text
Enterprise-RAG-Document-Assistant/
├── frontend/
│   ├── src/
│   └── module-5-frontend-final-integration/
│       └── Anshika-Singhroul/
├── backend/
│   ├── Embedding-and-Vector-Database/
│   ├── module-1-document-upload-processing/
│   │   └── Aniket-Mote/
│   ├── module-2-embeddings-vector-database/
│   │   └── Rishi-Kumar-Vangari/
│   ├── module-3-ai-rag-answer-generation/
│   │   └── Suyash-Tiwari/
│   └── module-4-backend-data-access/
│       └── Manthan-Domde/
├── database/
├── project-resources/
├── CONTRIBUTING.md
└── README.md
```

Modules 3 and 4 are reserved for their assigned contributors and currently contain no submitted files. Git does not track empty directories.

## Module and Contributor Assignments

| Module | Responsibility | Contributor |
|---|---|---|
| Module 1 | Document Upload and Processing | Aniket Mote |
| Module 2 | Embeddings and Vector Database | Rishi Kumar Vangari |
| Module 3 | AI and RAG Answer Generation | Suyash Tiwari |
| Module 4 | Backend and Data Access | Manthan Domde |
| Module 5 | Frontend and Final Integration | Anshika Singhroul |

These are responsibility assignments, not claims about Git commit authorship.

## Technology Stack

- Frontend: React and Vite
- Backend: Java 21 and Spring Boot
- Security: Spring Security
- Database: PostgreSQL and pgvector
- Migrations: Flyway
- AI integration: Ollama and embedding models
- Build tool: Maven

## Backend

Primary Maven application:

`backend/Embedding-and-Vector-Database/`

## Frontend

React and Vite application: `frontend/`

See `frontend/README.md` for setup instructions.

## Database

Runtime Flyway migrations:

`backend/Embedding-and-Vector-Database/src/main/resources/db/migration/`

See `database/README.md` for database documentation.

## Contribution Guidelines

See `CONTRIBUTING.md` for contribution and integration rules.

- Use individual feature branches.
- Submit changes through pull requests.
- Preserve other contributors' work.
- Never commit environment files, credentials, or API keys.

## Original File Preservation

Original files from the previous GitHub main branch are preserved under:

`project-resources/original-files/origin-main/`

They are retained for comparison and historical reference.