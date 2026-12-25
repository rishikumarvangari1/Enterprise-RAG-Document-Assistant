import { readDemoDocumentContents } from "./demoDocumentStorage";

const STOP_WORDS = new Set([
  "a", "an", "and", "are", "as", "at", "be", "by", "for", "from", "how",
  "i", "in", "is", "it", "of", "on", "or", "that", "the", "this", "to",
  "was", "what", "when", "where", "which", "who", "why", "with", "you",
  "hai", "hain", "ka", "ki", "ko", "kya", "mein", "mai", "se", "aur",
]);
const MAX_RESULTS = 3;
const MAX_SNIPPET_LENGTH = 600;

const tokenize = (value) =>
  (value.toLocaleLowerCase().match(/[\p{L}\p{N}]{2,}/gu) ?? [])
    .filter((term) => !STOP_WORDS.has(term));

const makeSnippet = (text, terms) => {
  const firstMatch = [...text.matchAll(/[\p{L}\p{N}]{2,}/gu)].find((match) =>
    terms.includes(match[0].toLocaleLowerCase())
  );
  const matchPosition = firstMatch?.index ?? 0;
  const start = Math.max(0, matchPosition - 120);
  const end = Math.min(text.length, start + MAX_SNIPPET_LENGTH);
  return `${start > 0 ? "…" : ""}${text.slice(start, end).trim()}${end < text.length ? "…" : ""}`;
};

export const searchLocalDocuments = async (question) => {
  const terms = [...new Set(tokenize(question))];
  if (terms.length === 0) {
    return {
      answer: "Add a few specific keywords from the PDF so local text search can find matching passages.",
      retrievedDocuments: 0,
      citations: [],
      localOnly: true,
    };
  }

  const documents = await readDemoDocumentContents();
  if (documents.length === 0) {
    return {
      answer: "No local files are saved yet. Upload a PDF or TXT file first, then search for words from it.",
      retrievedDocuments: 0,
      citations: [],
      localOnly: true,
    };
  }

  const matches = documents.flatMap((document) =>
    (document.chunks ?? document.pages ?? []).map((chunk) => {
      const words = chunk.text.toLocaleLowerCase().match(/[\p{L}\p{N}]{2,}/gu) ?? [];
      const frequencies = new Map();
      words.forEach((word) => frequencies.set(word, (frequencies.get(word) ?? 0) + 1));
      const score = terms.reduce((sum, term) => sum + (frequencies.get(term) ?? 0), 0);
      return { document, chunk, score };
    })
  );
  const rankedMatches = matches
    .filter((match) => match.score > 0)
    .sort((a, b) => b.score - a.score);
  const results = [];
  const seenPages = new Set();
  for (const match of rankedMatches) {
    const key = `${match.document.id}:${match.chunk.page ?? "text"}`;
    if (seenPages.has(key)) continue;
    seenPages.add(key);
    results.push(match);
    if (results.length === MAX_RESULTS) break;
  }
  const citations = results.map(({ document, chunk }) => ({
    id: `${document.id}:${chunk.page ?? "text"}`,
    documentName: document.name,
    page: chunk.page,
    snippet: makeSnippet(chunk.text, terms),
  }));
  const extractionNote = documents.some((document) => document.extractionError)
    ? "\n\nSome older saved files could not be read as selectable text; scanned PDFs require OCR, which is not available in local demo mode."
    : "";
  const answer = citations.length
    ? `Local keyword search found these passages. This is not an AI-generated answer.\n\n${citations
      .map((citation, index) => `${index + 1}. ${citation.documentName}${citation.page ? ` (page ${citation.page})` : ""}: ${citation.snippet}`)
      .join("\n\n")}${extractionNote}`
    : `No matching passage was found in the locally saved files. Try keywords that appear in the PDF text.${extractionNote}`;

  return {
    answer,
    retrievedDocuments: citations.length,
    citations,
    localOnly: true,
  };
};
