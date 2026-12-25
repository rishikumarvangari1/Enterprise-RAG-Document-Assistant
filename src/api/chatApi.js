import axiosClient from "./axiosClient";
import { ENDPOINTS, RAG_DEFAULTS } from "../utils/constants";

// Each source from the backend looks like:
// { id, snippet, metadata: { file_name, page_number, ... } }   (PDF)
// { id, snippet, metadata: { source } }                        (TXT, no page)
const normalizeSource = (source, index) => {
  const meta = source.metadata ?? {};
  return {
    id: source.id || String(index),
    documentName: meta.file_name ?? meta.source ?? "Unknown document",
    page: meta.page_number ?? null,
    snippet: source.snippet ?? "",
  };
};

// Converts the backend response into the shape the components use.
const normalizeAnswer = (data) => ({
  question: data.question,
  answer: data.answer,
  retrievedDocuments: data.retrievedDocuments ?? 0,
  citations: (data.sources ?? []).map(normalizeSource),
});

// Sends a question. Returns { question, answer, retrievedDocuments, citations }.
export const askQuestion = async (question) => {
  const response = await axiosClient.post(
    ENDPOINTS.ASK,
    {
      question,
      topK: RAG_DEFAULTS.TOP_K,
      similarityThreshold: RAG_DEFAULTS.SIMILARITY_THRESHOLD,
    },
    { timeout: 120000 } // the language model can take a while
  );

  if (response.data.success === false) {
    throw new Error(response.data.message || "The assistant could not answer.");
  }

  return normalizeAnswer(response.data);
};
