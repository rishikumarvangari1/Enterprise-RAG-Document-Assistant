import { uid } from "../utils/ids";
import pdfWorkerUrl from "pdfjs-dist/build/pdf.worker.min.mjs?url";

const DATABASE_NAME = "rag-local-demo";
const STORE_NAME = "documents";

const extractPages = async (file) => {
  if (!file.name.toLowerCase().endsWith(".pdf")) {
    const text = (await file.text()).trim();
    if (!text) throw new Error("This text file does not contain readable text.");
    return [{ page: null, text }];
  }

  const { getDocument, GlobalWorkerOptions } = await import("pdfjs-dist");
  GlobalWorkerOptions.workerSrc = pdfWorkerUrl;
  const loadingTask = getDocument({ data: await file.arrayBuffer() });
  try {
    const pdf = await loadingTask.promise;
    const pages = [];
    for (let pageNumber = 1; pageNumber <= pdf.numPages; pageNumber += 1) {
      const page = await pdf.getPage(pageNumber);
      const content = await page.getTextContent();
      const text = content.items
        .map((item) => ("str" in item ? item.str : ""))
        .join(" ")
        .replace(/\s+/g, " ")
        .trim();
      if (text) pages.push({ page: pageNumber, text });
      page.cleanup();
    }

    if (pages.length === 0) {
      throw new Error("No selectable text was found. Scanned PDFs need OCR, which local demo mode does not provide.");
    }
    return pages;
  } finally {
    await loadingTask.destroy();
  }
};

const openDatabase = () =>
  new Promise((resolve, reject) => {
    if (!globalThis.indexedDB) {
      reject(new Error("This browser does not support local demo file storage."));
      return;
    }

    const request = indexedDB.open(DATABASE_NAME, 1);
    request.onupgradeneeded = () => {
      request.result.createObjectStore(STORE_NAME, { keyPath: "id" });
    };
    request.onsuccess = () => resolve(request.result);
    request.onerror = () =>
      reject(new Error("Could not open browser storage for the demo file."));
  });

export const saveDemoDocument = async (file) => {
  const pages = await extractPages(file);
  const database = await openDatabase();
  const document = {
    id: uid(),
    name: file.name,
    size: file.size,
    totalChunks: 0,
    status: "LOCAL_ONLY",
    localOnly: true,
    uploadedAt: new Date().toISOString(),
    pageCount: pages.length,
    pages,
    file,
  };

  await new Promise((resolve, reject) => {
    const transaction = database.transaction(STORE_NAME, "readwrite");
    transaction.objectStore(STORE_NAME).add(document);
    transaction.oncomplete = resolve;
    transaction.onerror = () =>
      reject(new Error("Could not save the file in this browser."));
    transaction.onabort = () =>
      reject(new Error("Saving the file in this browser was aborted."));
  });

  return document;
};

export const listDemoDocuments = async () => {
  const database = await openDatabase();

  return new Promise((resolve, reject) => {
    const transaction = database.transaction(STORE_NAME, "readonly");
    const request = transaction.objectStore(STORE_NAME).getAll();
    request.onsuccess = () =>
      resolve(
        request.result
          .map(({ file: _file, pages: _pages, ...document }) => ({
            ...document,
            pageCount: document.pageCount ?? 0,
          }))
          .sort((a, b) => new Date(b.uploadedAt) - new Date(a.uploadedAt))
      );
    request.onerror = () =>
      reject(new Error("Could not read local demo files from this browser."));
  });
};

export const readDemoDocumentContents = async () => {
  const database = await openDatabase();

  return new Promise((resolve, reject) => {
    const transaction = database.transaction(STORE_NAME, "readonly");
    const request = transaction.objectStore(STORE_NAME).getAll();
    request.onsuccess = async () => {
      try {
        const documents = await Promise.all(
          request.result.map(async (document) => {
            if (Array.isArray(document.pages)) return document;
            try {
              const pages = await extractPages(document.file);
              return { ...document, pages, pageCount: pages.length };
            } catch (error) {
              return {
                ...document,
                pages: [],
                pageCount: 0,
                extractionError: error.message,
              };
            }
          })
        );
        const changed = documents.filter(
          (document) => !request.result.find((existing) => existing.id === document.id)?.pages
        );
        if (changed.length > 0) {
          await new Promise((saveResolve, saveReject) => {
            const writeTransaction = database.transaction(STORE_NAME, "readwrite");
            changed.forEach((document) => writeTransaction.objectStore(STORE_NAME).put(document));
            writeTransaction.oncomplete = saveResolve;
            writeTransaction.onerror = () =>
              saveReject(new Error("Could not save extracted text for older local files."));
            writeTransaction.onabort = () =>
              saveReject(new Error("Saving extracted text for older local files was aborted."));
          });
        }
        resolve(documents);
      } catch (error) {
        reject(error);
      }
    };
    request.onerror = () =>
      reject(new Error("Could not read local demo files for search."));
  });
};
