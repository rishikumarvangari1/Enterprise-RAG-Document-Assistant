import { useEffect, useState } from "react";
import Card from "../components/common/Card";
import Button from "../components/common/Button";
import ErrorMessage from "../components/common/ErrorMessage";
import {
  listCollections,
  uploadDocumentFile,
  extractErrorMessage,
} from "../services/api";

function UploadPage() {
  const [file, setFile] = useState(null);
  const [collectionId, setCollectionId] = useState("");
  const [collections, setCollections] = useState([]);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState("");
  const [result, setResult] = useState(null);

  useEffect(() => {
    listCollections()
      .then((data) => setCollections(Array.isArray(data) ? data : []))
      .catch(() => {});
  }, []);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!file) {
      setError("Please select a file to upload.");
      return;
    }
    setUploading(true);
    setError("");
    setResult(null);
    try {
      const response = await uploadDocumentFile(file, collectionId || null);
      setResult(response);
      setFile(null);
      e.target.reset();
    } catch (err) {
      setError(extractErrorMessage(err, "Upload failed."));
    } finally {
      setUploading(false);
    }
  };

  return (
    <div style={{ display: "grid", gap: "24px", maxWidth: "720px" }}>
      {error && <ErrorMessage message={error} />}

      {result && (
        <div
          style={{
            padding: "14px 16px",
            borderRadius: "8px",
            background: "#ecfdf5",
            color: "#065f46",
            border: "1px solid #a7f3d0",
          }}
        >
          <strong>{result.message}</strong>
          <div>Stored chunks: {result.totalChunks}</div>
          {result.collectionId && <div>Collection ID: {result.collectionId}</div>}
        </div>
      )}

      <Card title="Upload &amp; Embed Document">
        <form onSubmit={handleSubmit} style={{ display: "grid", gap: "16px" }}>
          <label style={{ display: "grid", gap: "6px" }}>
            Supported files: PDF, TXT, MD, CSV, JSON, HTML (max 10 MB)
            <input
              type="file"
              accept=".pdf,.txt,.md,.markdown,.csv,.json,.html,.htm"
              onChange={(e) => setFile(e.target.files?.[0] || null)}
            />
          </label>

          <label style={{ display: "grid", gap: "6px" }}>
            Collection (optional)
            <select
              value={collectionId}
              onChange={(e) => setCollectionId(e.target.value)}
              style={{
                padding: "10px 12px",
                borderRadius: "8px",
                border: "1px solid #cbd5e1",
              }}
            >
              <option value="">Default (No collection)</option>
              {collections.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name} (#{c.id})
                </option>
              ))}
            </select>
          </label>

          <div>
            <Button type="submit" loading={uploading}>
              Process &amp; Store Vectors
            </Button>
          </div>
        </form>
      </Card>
    </div>
  );
}

export default UploadPage;
