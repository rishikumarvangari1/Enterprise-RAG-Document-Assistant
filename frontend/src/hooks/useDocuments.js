import { useEffect, useState } from "react";
import { getDocuments } from "../api/documentApi";
import useUploads from "./useUploads";
import useAuth from "./useAuth";

// Loads the document list (newest first) and tracks loading and error state.
function useDocuments() {
  const [documents, setDocuments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reloadKey, setReloadKey] = useState(0); // change it to reload
  // When an upload finishes the list is refreshed quietly, with no loading screen.
  const { completedUploads } = useUploads();
  const { isDemo } = useAuth();

  useEffect(() => {
    let cancelled = false; // ignore the result if the page was left meanwhile

    getDocuments(isDemo)
      .then((docs) => {
        if (cancelled) return;
        const sorted = [...docs].sort(
          (a, b) => new Date(b.uploadedAt) - new Date(a.uploadedAt)
        );
        setDocuments(sorted);
        setError("");
      })
      .catch((err) => {
        if (!cancelled) setError(err.message);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [reloadKey, completedUploads, isDemo]);

  const reload = () => {
    setLoading(true);
    setError("");
    setReloadKey((key) => key + 1);
  };

  return { documents, loading, error, reload };
}

export default useDocuments;
