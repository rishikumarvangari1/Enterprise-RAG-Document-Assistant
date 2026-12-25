import { readJSON, storageKey, writeJSON } from "../utils/storage";

// The backend has no "list documents" endpoint, so uploads are remembered
// in this browser.
const KEY = storageKey("documents");

export const loadDocuments = () => readJSON(KEY, []);

// Newest document goes first.
export const addDocument = (doc) => writeJSON(KEY, [doc, ...loadDocuments()]);
