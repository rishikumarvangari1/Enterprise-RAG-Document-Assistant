import { useRef, useState } from "react";
import { UploadContext } from "./uploadContext";
import { uploadDocument } from "../api/documentApi";
import { saveDemoDocument } from "../api/demoDocumentStorage";
import { logActivity } from "../api/activityLog";
import { validateFile } from "../utils/validators";
import { uid } from "../utils/ids";
import useAuth from "../hooks/useAuth";

// Each queue item has one of these statuses:
//   ready       chosen, waiting for the user to press Upload
//   queued      waiting for its turn
//   uploading   file is being sent
//   processing  file arrived, backend is extracting text and creating embeddings
//   done        indexed successfully
//   failed      the upload failed (can be retried)
//   rejected    the file was not accepted (wrong type, too large, duplicate)
const ACTIVE = ["queued", "uploading", "processing"];

// Lives at the top of the app, so uploads keep running while the user
// moves between pages.
function UploadProvider({ children }) {
  const { isDemo } = useAuth();
  const [items, setItems] = useState([]);
  const [busy, setBusy] = useState(false);
  const [completedUploads, setCompletedUploads] = useState(0); // goes up after each success
  const queueRef = useRef([]); // files waiting to be sent, in order
  const processingRef = useRef(false); // true while the loop below is running

  const patch = (id, changes) =>
    setItems((prev) => prev.map((i) => (i.id === id ? { ...i, ...changes } : i)));

  // Uploads queued files one at a time.
  const processQueue = async () => {
    if (processingRef.current) return;
    processingRef.current = true;
    setBusy(true);

    while (queueRef.current.length > 0) {
      const { id, file } = queueRef.current.shift();
      patch(id, { status: "uploading", progress: 0, error: "" });

      try {
        let document;
        if (isDemo) {
          patch(id, { status: "processing", progress: 100 });
          document = await saveDemoDocument(file);
        } else {
          ({ document } = await uploadDocument(file, (percent) =>
            patch(id, {
              progress: percent,
              status: percent >= 100 ? "processing" : "uploading",
            })
          ));
        }
        patch(id, { status: "done", progress: 100, document });
        setCompletedUploads((count) => count + 1);
        logActivity("upload_success", { name: file.name, chunks: document.totalChunks });
      } catch (err) {
        patch(id, { status: "failed", error: err.message });
        logActivity("upload_failed", { name: file.name, message: err.message });
      }
    }

    processingRef.current = false;
    setBusy(false);
  };

  const enqueue = (entries) => {
    queueRef.current.push(...entries.map(({ id, file }) => ({ id, file })));
    processQueue();
  };

  // Adds files to the list. With autoStart they begin uploading immediately.
  const addFiles = (fileList, { autoStart = false } = {}) => {
    const files = Array.from(fileList);
    if (files.length === 0) return;

    const created = [];
    files.forEach((file) => {
      // A file counts as a duplicate if the same name and size is still in progress.
      const isDuplicate = [...items, ...created].some(
        (other) =>
          other.name === file.name &&
          other.size === file.size &&
          (other.status === "ready" || ACTIVE.includes(other.status))
      );
      const problem = isDuplicate ? "This file is already in the list." : validateFile(file);

      created.push({
        id: uid(),
        file,
        name: file.name,
        size: file.size,
        status: problem ? "rejected" : autoStart ? "queued" : "ready",
        progress: 0,
        error: problem ?? "",
        document: null,
      });
    });

    setItems((prev) => [...prev, ...created]);
    if (autoStart) enqueue(created.filter((i) => i.status === "queued"));
  };

  // Starts uploading every file that is "ready".
  const startAll = () => {
    const ready = items.filter((i) => i.status === "ready");
    if (ready.length === 0) return;
    setItems((prev) => prev.map((i) => (i.status === "ready" ? { ...i, status: "queued" } : i)));
    enqueue(ready);
  };

  const retry = (id) => {
    const item = items.find((i) => i.id === id);
    if (!item || item.status !== "failed") return;
    patch(id, { status: "queued", error: "", progress: 0 });
    enqueue([item]);
  };

  // Removes an item. Files that are being sent right now cannot be removed.
  const remove = (id) => {
    const item = items.find((i) => i.id === id);
    if (!item || item.status === "uploading" || item.status === "processing") return;
    queueRef.current = queueRef.current.filter((q) => q.id !== id);
    setItems((prev) => prev.filter((i) => i.id !== id));
  };

  const clearFinished = () =>
    setItems((prev) =>
      prev.filter((i) => !["done", "failed", "rejected"].includes(i.status))
    );

  const value = {
    items,
    busy,
    completedUploads,
    readyCount: items.filter((i) => i.status === "ready").length,
    finishedCount: items.filter((i) => ["done", "failed", "rejected"].includes(i.status))
      .length,
    addFiles,
    startAll,
    retry,
    remove,
    clearFinished,
  };

  return <UploadContext.Provider value={value}>{children}</UploadContext.Provider>;
}

export default UploadProvider;
