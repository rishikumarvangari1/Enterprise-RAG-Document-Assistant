// Page URLs live here. If a URL changes, only this file changes.
export const ROUTES = {
  DASHBOARD: "/",
  LOGIN: "/login",
  UPLOAD: "/upload",
  DOCUMENTS: "/documents",
  CHAT: "/chat",
};

// Address of the Spring Boot server, set with VITE_API_BASE_URL.
// Leave it empty in development: requests then go to the page's own address
// and Vite forwards /api/* to Spring Boot (see vite.config.js), so no CORS
// setup is needed. Set it to a full address (for example http://localhost:8082)
// to call the server directly; the backend must then allow this origin (CORS).
export const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? "").replace(/\/+$/, "");

// Endpoints provided by the Spring Boot backend.
export const ENDPOINTS = {
  LOGIN: "/api/auth/login",
  REGISTER: "/api/auth/register",
  UPLOAD: "/api/documents/upload",
  ASK: "/api/rag/ask",
  HEALTH: "/api/monitoring/health",
};

// Upload rules. They mirror the backend's DocumentProcessingService.
export const UPLOAD_RULES = {
  ALLOWED_EXTENSIONS: [".pdf", ".txt"],
  MAX_SIZE_MB: 10,
};

// Search settings sent with each question (backend allows topK 1 to 20).
export const RAG_DEFAULTS = {
  TOP_K: 5,
  SIMILARITY_THRESHOLD: 0.0,
};

// How often the app re-checks the backend connection (live mode only).
export const HEALTH_POLL_MS = 30000;
