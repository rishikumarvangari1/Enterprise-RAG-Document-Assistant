import { useEffect, useState } from "react";
import { Search } from "lucide-react";
import Card from "../components/common/Card";
import Button from "../components/common/Button";
import ErrorMessage from "../components/common/ErrorMessage";
import EmptyState from "../components/common/EmptyState";
import {
  listCollections,
  searchDocuments,
  hybridSearchDocuments,
  deleteVectorDocument,
  compareEmbeddingSimilarity,
  getStoredUser,
  extractErrorMessage,
} from "../services/api";

function DocumentsPage() {
  const user = getStoredUser();
  const isAdmin = user?.role === "ADMIN";
  const [query, setQuery] = useState("");
  const [mode, setMode] = useState("hybrid");
  const [topK, setTopK] = useState(5);
  const [threshold, setThreshold] = useState(0);
  const [collectionId, setCollectionId] = useState("");
  const [collections, setCollections] = useState([]);
  const [results, setResults] = useState([]);
  const [searched, setSearched] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [textA, setTextA] = useState("");
  const [textB, setTextB] = useState("");
  const [metric, setMetric] = useState("COSINE");
  const [simResult, setSimResult] = useState(null);
  const [simLoading, setSimLoading] = useState(false);

  useEffect(() => {
    listCollections()
      .then((data) => setCollections(Array.isArray(data) ? data : []))
      .catch(() => {});
  }, []);

  const handleSearch = async (e) => {
    e.preventDefault();
    if (!query.trim()) return;
    setLoading(true);
    setError("");
    setSearched(true);
    try {
      const payload = {
        query: query.trim(),
        topK: Number(topK),
        similarityThreshold: Number(threshold),
      };
      if (collectionId) {
        payload.collectionId = Number(collectionId);
      }
      const data =
        mode === "hybrid"
          ? await hybridSearchDocuments(payload)
          : await searchDocuments(payload);
      setResults(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(extractErrorMessage(err, "Search failed."));
    } finally {
      setLoading(false);
    }
  };

  const handleCompare = async (e) => {
    e.preventDefault();
    if (!textA.trim() || !textB.trim()) return;
    setSimLoading(true);
    setError("");
    setSimResult(null);
    try {
      const data = await compareEmbeddingSimilarity({
        textA: textA.trim(),
        textB: textB.trim(),
        metric,
      });
      setSimResult(data);
    } catch (err) {
      setError(extractErrorMessage(err, "Similarity comparison failed."));
    } finally {
      setSimLoading(false);
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm(`Delete vector document "${id}"?`)) return;
    setError("");
    try {
      await deleteVectorDocument(id);
      setResults((prev) => prev.filter((doc) => doc.id !== id));
    } catch (err) {
      setError(extractErrorMessage(err, "Delete failed."));
    }
  };

  return (
    <div style={{ display: "grid", gap: "24px" }}>
      {error && <ErrorMessage message={error} />}

      <Card title="Semantic &amp; Hybrid Vector Search">
        <form onSubmit={handleSearch} style={{ display: "grid", gap: "12px" }}>
          <input
            type="text"
            required
            placeholder="Enter a semantic or keyword search query..."
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            style={{
              padding: "10px 12px",
              borderRadius: "8px",
              border: "1px solid #cbd5e1",
            }}
          />

          <div
            style={{
              display: "grid",
              gridTemplateColumns: "repeat(auto-fit, minmax(150px, 1fr))",
              gap: "12px",
            }}
          >
            <label style={{ display: "grid", gap: "4px", fontSize: "0.85rem" }}>
              Mode
              <select
                value={mode}
                onChange={(e) => setMode(e.target.value)}
                style={{ padding: "8px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
              >
                <option value="hybrid">Hybrid (Vector + Keyword)</option>
                <option value="semantic">Semantic (Vector only)</option>
              </select>
            </label>

            <label style={{ display: "grid", gap: "4px", fontSize: "0.85rem" }}>
              Top K
              <input
                type="number"
                min={1}
                max={100}
                value={topK}
                onChange={(e) => setTopK(e.target.value)}
                style={{ padding: "8px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
              />
            </label>

            <label style={{ display: "grid", gap: "4px", fontSize: "0.85rem" }}>
              Similarity Threshold
              <input
                type="number"
                min={0}
                max={1}
                step={0.05}
                value={threshold}
                onChange={(e) => setThreshold(e.target.value)}
                style={{ padding: "8px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
              />
            </label>

            <label style={{ display: "grid", gap: "4px", fontSize: "0.85rem" }}>
              Collection
              <select
                value={collectionId}
                onChange={(e) => setCollectionId(e.target.value)}
                style={{ padding: "8px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
              >
                <option value="">All collections</option>
                {collections.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </label>
          </div>

          <div>
            <Button type="submit" loading={loading}>
              Search Vectors
            </Button>
          </div>
        </form>
      </Card>

      {searched && !loading && results.length === 0 ? (
        <Card>
          <EmptyState
            icon={Search}
            title="No matching chunks found"
            description="Try lowering the similarity threshold or switching to Hybrid search."
          />
        </Card>
      ) : (
        <div style={{ display: "grid", gap: "12px" }}>
          {results.map((doc, idx) => (
            <Card
              key={doc.id || idx}
              title={
                doc.metadata?.source || doc.metadata?.file_name || `Chunk #${idx + 1}`
              }
            >
              <p style={{ marginTop: 0, whiteSpace: "pre-wrap" }}>{doc.text}</p>
              <div
                style={{
                  display: "flex",
                  flexWrap: "wrap",
                  gap: "12px",
                  alignItems: "center",
                  justifyContent: "space-between",
                  fontSize: "0.8rem",
                  opacity: 0.75,
                }}
              >
                <div>
                  {doc.id && <span>ID: {doc.id} • </span>}
                  {doc.metadata?.embedding_model && (
                    <span>Model: {doc.metadata.embedding_model} • </span>
                  )}
                  {typeof doc.metadata?.hybridScore === "number" && (
                    <span>Hybrid Score: {doc.metadata.hybridScore.toFixed(4)}</span>
                  )}
                  {typeof doc.score === "number" && (
                    <span>Score: {doc.score.toFixed(4)}</span>
                  )}
                </div>
                {isAdmin && doc.id && (
                  <Button variant="danger" onClick={() => handleDelete(doc.id)}>
                    Delete
                  </Button>
                )}
              </div>
            </Card>
          ))}
        </div>
      )}

      <Card title="Embedding Similarity Analyzer">
        <form onSubmit={handleCompare} style={{ display: "grid", gap: "12px" }}>
          <div
            style={{
              display: "grid",
              gridTemplateColumns: "repeat(auto-fit, minmax(220px, 1fr))",
              gap: "12px",
            }}
          >
            <input
              type="text"
              required
              placeholder="Text A"
              value={textA}
              onChange={(e) => setTextA(e.target.value)}
              style={{ padding: "10px 12px", borderRadius: "8px", border: "1px solid #cbd5e1" }}
            />
            <input
              type="text"
              required
              placeholder="Text B"
              value={textB}
              onChange={(e) => setTextB(e.target.value)}
              style={{ padding: "10px 12px", borderRadius: "8px", border: "1px solid #cbd5e1" }}
            />
          </div>
          <div style={{ display: "flex", gap: "12px", alignItems: "center", flexWrap: "wrap" }}>
            <select
              value={metric}
              onChange={(e) => setMetric(e.target.value)}
              style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
            >
              <option value="COSINE">Cosine Similarity</option>
              <option value="EUCLIDEAN">Euclidean Distance</option>
              <option value="DOT_PRODUCT">Dot Product</option>
            </select>
            <Button type="submit" loading={simLoading}>
              Compare Embeddings
            </Button>
            {simResult && (
              <span style={{ fontSize: "0.9rem", fontWeight: 600 }}>
                {simResult.metric}: {Number(simResult.score).toFixed(4)} ({simResult.dimensions}d)
              </span>
            )}
          </div>
        </form>
      </Card>
    </div>
  );
}

export default DocumentsPage;
