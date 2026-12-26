# Enterprise RAG Document Assistant: Frontend

React + Vite frontend for the Spring Boot RAG backend in this repository
(Module 5: frontend and final integration).

Pages: **Dashboard**, **Upload**, **Documents**, **AI Assistant** (chat with source citations).

## Requirements

- Node.js 18 or newer (20 LTS recommended)
- The Spring Boot backend on port 8082 (only needed in live mode)

## Setup

```bash
cd frontend
npm install
cp .env.example .env
npm run dev
```

Open http://localhost:5173/login

## Configuration

In development, the login page offers local demo accounts. Local demo uploads are
processed in the browser; backend accounts use the Spring Boot service.

Edit `.env`, then restart `npm run dev` (Vite reads it only at start-up).

| Variable | Meaning |
|---|---|
| `VITE_API_BASE_URL` | Address of the backend. **Leave it empty in development**: Vite forwards `/api/*` to `http://localhost:8082` (see `vite.config.js`), so no CORS setup is needed. Set a full address such as `http://localhost:8082` to call the server directly; the backend must then allow this origin (CORS). |

Never put passwords, API keys or signing secrets in `.env` files of the frontend. Everything
in `VITE_` variables is visible in the browser.

## Backend endpoints used

| Feature | Request |
|---|---|
| Upload | `POST /api/documents/upload`, `multipart/form-data`, field `file` (PDF or TXT, max 10 MB) |
| Ask a question | `POST /api/rag/ask` with `{ "question", "topK": 5, "similarityThreshold": 0 }` |
| Connection status | `GET /api/monitoring/health` (checked at start-up and every 30 seconds) |

Backend errors arrive as `{ "success": false, "message": "..." }`. The message is shown to the user.
No other endpoints are used.

### How responses are used

- **Upload** returns `totalChunks`. The backend sends no document id, name or size, so the
  frontend builds the document record from the uploaded `File`.
- **Ask** returns `answer`, `retrievedDocuments` and `sources[]`. Each source has `snippet` and
  `metadata`. PDF sources use `metadata.file_name` and `metadata.page_number`; TXT sources use
  `metadata.source` and have no page. The mapping is in `src/api/chatApi.js`.

## Local demo mode and backend mode

| Feature | Local demo account | Backend account |
|---|---|---|
| Upload PDF/TXT | Extracted, chunked and saved in this browser | Sent to `/api/documents/upload` for backend indexing |
| Ask/search | Local keyword search over extracted text; not an AI-generated answer | Answer and citations from `/api/rag/ask` |
| File storage | This browser's IndexedDB | Backend storage |
| Requirements | Development build; selectable PDF text (scanned PDFs need OCR) | Spring Boot backend on port 8082 |

Local demo passwords are hashed in browser storage. Local demo files and extracted
text never leave this browser. To use backend processing, start the Spring Boot
service and sign in with a backend account. The frontend's upload queue shows
individual upload or processing failures so they can be retried.

## Known limitations

- **No document list endpoint.** The backend cannot list or delete documents. The Documents page and
  Dashboard figures cover only files uploaded from this browser (kept in `localStorage`).
  When `GET /api/documents` exists, change `getDocuments()` in `src/api/documentApi.js`.
- **No streaming.** The backend returns the whole answer at once.
- **Questions are independent.** The backend has no conversation memory. Chat history is a
  record kept in this browser, not context sent to the model.
- **Activity and counters** on the Dashboard ("Questions", "Upload errors", Activity list) are
  recorded in this browser only.

## Project structure

```
src/
  api/          All backend communication. Nothing else knows about HTTP.
  context/      Providers kept above the pages: health check, upload queue, chat.
  hooks/        useDocuments, useUploads, useChat, useBackendHealth, useActivity
  components/
    common/     Button, Panel, Badge, Skeleton, EmptyState, ErrorMessage...
    layout/     Sidebar, MainLayout, PageHeader
    dashboard/  StatTile, QuickUpload, RecentDocuments, ProcessingStats, SystemPanel, ActivityFeed
    documents/  Dropzone, UploadQueue, DocumentTable, DocumentDetails
    chat/       ConversationList, ChatThread, MessageBubble, CitationList, ChatInput
  pages/        One file per screen
  utils/        constants, formatters, validators, stats, storage, ids
  styles/       variables.css (design tokens), global.css
```

Pages use hooks, hooks use `api/`, and components only display data.
Uploads and pending answers live in providers, so they keep running when you change page.

## Scripts

```bash
npm run dev      # development server
npm run build    # production build into dist/
npm run lint     # check the code
npm run preview  # serve the production build
```
