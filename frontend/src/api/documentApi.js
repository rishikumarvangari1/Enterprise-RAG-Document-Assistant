import axiosClient from "./axiosClient";
import { ENDPOINTS } from "../utils/constants";
import { loadDocuments, addDocument } from "./documentStorage";
import { listDemoDocuments } from "./demoDocumentStorage";
import { uid } from "../utils/ids";

// Returns an array of documents.
// The backend has no "list documents" endpoint yet, so this shows only the
// files uploaded from this browser.
// When GET /api/documents exists, replace the body with:
//   const response = await axiosClient.get("/api/documents");
//   return response.data;
export const getDocuments = async (isDemo = false) =>
  isDemo ? listDemoDocuments() : loadDocuments();

// Uploads one file. onProgress(percent) is optional.
// Returns { document, message }.
export const uploadDocument = async (file, onProgress) => {
  // FormData is how browsers send files. The field name "file" must match
  // @RequestParam("file") in the Spring controller.
  const formData = new FormData();
  formData.append("file", file);

  // Do NOT set Content-Type by hand. Axios adds it with the correct
  // multipart "boundary" value, and setting it manually breaks the upload.
  const response = await axiosClient.post(ENDPOINTS.UPLOAD, formData, {
    timeout: 180000, // the server embeds every chunk before it replies
    onUploadProgress: (event) => {
      if (event.total) onProgress?.(Math.round((event.loaded * 100) / event.total));
    },
  });
  const data = response.data;
  if (data?.success === false) {
    throw new Error(data.message || "The server could not process this file.");
  }
  if (!Number.isInteger(data?.totalChunks) || data.totalChunks < 0) {
    throw new Error("The server response did not include a valid processed chunk count.");
  }

  // The backend sends no id, name or size, so we build the record ourselves.
  const document = {
    id: uid(),
    name: file.name,
    size: file.size,
    totalChunks: data.totalChunks,
    status: "PROCESSED", // the server only replies after everything is stored
    uploadedAt: new Date().toISOString(),
  };

  addDocument(document);
  return { document, message: data.message };
};
