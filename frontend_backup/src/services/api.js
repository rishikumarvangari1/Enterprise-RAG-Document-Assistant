import axios from "axios";

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || "http://localhost:8082";

const TOKEN_KEY = "rag_access_token";
const USER_KEY = "rag_user";

export const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 60000,
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY);
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

export function getStoredToken() {
  return localStorage.getItem(TOKEN_KEY);
}

export function getStoredUser() {
  try {
    const raw = localStorage.getItem(USER_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function saveAuthSession(authResponse) {
  if (authResponse?.accessToken) {
    localStorage.setItem(TOKEN_KEY, authResponse.accessToken);
  }
  if (authResponse?.user) {
    localStorage.setItem(USER_KEY, JSON.stringify(authResponse.user));
  }
}

export function clearAuthSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

export function extractErrorMessage(error, fallback = "Request failed") {
  return (
    error?.response?.data?.message ||
    error?.message ||
    fallback
  );
}

// Auth API
export const loginUser = (email, password) =>
  api.post("/api/auth/login", { email, password }).then((r) => r.data);

export const registerUser = (email, password) =>
  api.post("/api/auth/register", { email, password }).then((r) => r.data);

// Monitoring & Health API
export const getHealth = () =>
  api.get("/api/monitoring/health").then((r) => r.data);

export const getDiagnostics = () =>
  api.get("/api/monitoring/diagnostics").then((r) => r.data);

export const getEmbeddingMetrics = () =>
  api.get("/api/monitoring/embeddings").then((r) => r.data);

export const getRetrievalMetrics = () =>
  api.get("/api/monitoring/retrieval").then((r) => r.data);

export const getVectorIntegrity = () =>
  api.get("/api/monitoring/vector-integrity").then((r) => r.data);

export const getVectorIndexPerformance = () =>
  api.get("/api/monitoring/vector-index-performance").then((r) => r.data);

// Embedding & Search API
export const getEmbeddingInfo = () =>
  api.get("/api/embeddings/info").then((r) => r.data);

export const clearEmbeddingCache = () =>
  api.post("/api/embeddings/cache/clear").then((r) => r.data);

export const searchDocuments = (payload) =>
  api.post("/api/embeddings/search", payload).then((r) => r.data);

export const hybridSearchDocuments = (payload) =>
  api.post("/api/embeddings/hybrid-search", payload).then((r) => r.data);

export const checkDuplicates = (payload) =>
  api.post("/api/embeddings/check-duplicates", payload).then((r) => r.data);

export const deleteVectorDocument = (id) =>
  api.delete(`/api/embeddings/${encodeURIComponent(id)}`).then((r) => r.data);

export const compareEmbeddingSimilarity = (payload) =>
  api.post("/api/embeddings/similarity", payload).then((r) => r.data);

// Collections API
export const listCollections = () =>
  api.get("/api/collections").then((r) => r.data);

export const createCollection = (name, description) =>
  api.post("/api/collections", { name, description }).then((r) => r.data);

export const updateCollection = (id, name, description) =>
  api.put(`/api/collections/${id}`, { name, description }).then((r) => r.data);

export const deleteCollection = (id) =>
  api.delete(`/api/collections/${id}`).then((r) => r.data);

// Documents API
export const uploadDocumentFile = (file, collectionId) => {
  const formData = new FormData();
  formData.append("file", file);
  if (collectionId) {
    formData.append("collectionId", String(collectionId));
  }
  return api
    .post("/api/documents/upload", formData, {
      headers: { "Content-Type": "multipart/form-data" },
    })
    .then((r) => r.data);
};

// RAG Chat API
export const askRagQuestion = (payload) =>
  api.post("/api/rag/ask", payload).then((r) => r.data);
