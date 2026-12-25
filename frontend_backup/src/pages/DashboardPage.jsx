import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import Card from "../components/common/Card";
import Button from "../components/common/Button";
import Loader from "../components/common/Loader";
import ErrorMessage from "../components/common/ErrorMessage";
import StatusBadge from "../components/common/StatusBadge";
import {
  getHealth,
  getEmbeddingInfo,
  listCollections,
  clearEmbeddingCache,
  getStoredUser,
  extractErrorMessage,
} from "../services/api";
import { ROUTES } from "../utils/constants";

function DashboardPage() {
  const user = getStoredUser();
  const isAdmin = user?.role === "ADMIN";
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [health, setHealth] = useState(null);
  const [embeddingInfo, setEmbeddingInfo] = useState(null);
  const [collections, setCollections] = useState([]);
  const [clearing, setClearing] = useState(false);
  const [notice, setNotice] = useState("");

  const loadData = async () => {
    setLoading(true);
    setError("");
    try {
      const [h, info, cols] = await Promise.all([
        getHealth(),
        getEmbeddingInfo(),
        listCollections(),
      ]);
      setHealth(h);
      setEmbeddingInfo(info);
      setCollections(Array.isArray(cols) ? cols : []);
    } catch (err) {
      setError(extractErrorMessage(err, "Failed to load dashboard data."));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    let active = true;
    Promise.all([getHealth(), getEmbeddingInfo(), listCollections()])
      .then(([h, info, cols]) => {
        if (!active) return;
        setHealth(h);
        setEmbeddingInfo(info);
        setCollections(Array.isArray(cols) ? cols : []);
      })
      .catch((err) => {
        if (!active) return;
        setError(extractErrorMessage(err, "Failed to load dashboard data."));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const handleClearCache = async () => {
    setClearing(true);
    setNotice("");
    setError("");
    try {
      const res = await clearEmbeddingCache();
      setNotice(`Cleared ${res.evictedEntries} cached embedding entries.`);
      const info = await getEmbeddingInfo();
      setEmbeddingInfo(info);
    } catch (err) {
      setError(extractErrorMessage(err, "Failed to clear embedding cache."));
    } finally {
      setClearing(false);
    }
  };

  if (loading) {
    return <Loader text="Loading workspace metrics..." />;
  }

  return (
    <div style={{ display: "grid", gap: "24px" }}>
      {error && <ErrorMessage message={error} onRetry={loadData} />}
      {notice && (
        <div
          style={{
            padding: "12px 16px",
            borderRadius: "8px",
            background: "#ecfdf5",
            color: "#065f46",
            border: "1px solid #a7f3d0",
          }}
        >
          {notice}
        </div>
      )}

      <div
        style={{
          display: "grid",
          gridTemplateColumns: "repeat(auto-fit, minmax(220px, 1fr))",
          gap: "16px",
        }}
      >
        <Card title="System Health">
          <div style={{ display: "flex", alignItems: "center", gap: "12px" }}>
            <StatusBadge status={health?.status === "UP" ? "PROCESSED" : "FAILED"} />
            <strong>{health?.status || "UNKNOWN"}</strong>
          </div>
          {health?.timestamp && (
            <p style={{ margin: "8px 0 0", fontSize: "0.85rem", opacity: 0.7 }}>
              Checked: {new Date(health.timestamp).toLocaleString()}
            </p>
          )}
        </Card>

        <Card title="Embedding Model">
          <div style={{ fontWeight: 600 }}>
            {embeddingInfo?.defaultModel || "—"}
          </div>
          <p style={{ margin: "6px 0 0", fontSize: "0.85rem", opacity: 0.7 }}>
            Provider: {embeddingInfo?.provider || "—"} • Dim:{" "}
            {embeddingInfo?.expectedDimensions ?? "—"} • Version:{" "}
            {embeddingInfo?.modelVersion || "—"}
          </p>
        </Card>

        <Card title="Embedding Cache">
          <div style={{ fontWeight: 600 }}>
            {embeddingInfo?.cacheSize ?? 0} / {embeddingInfo?.cacheMaxSize ?? 0}
          </div>
          <p style={{ margin: "6px 0 0", fontSize: "0.85rem", opacity: 0.7 }}>
            {embeddingInfo?.cacheEnabled ? "Enabled" : "Disabled"} • L2 Norm:{" "}
            {embeddingInfo?.normalizationEnabled ? "On" : "Off"}
          </p>
          {isAdmin && (
            <div style={{ marginTop: "10px" }}>
              <Button
                variant="secondary"
                loading={clearing}
                onClick={handleClearCache}
              >
                Clear cache
              </Button>
            </div>
          )}
        </Card>

        <Card title="Collections">
          <div style={{ fontSize: "1.5rem", fontWeight: 700 }}>
            {collections.length}
          </div>
          <p style={{ margin: "6px 0 0", fontSize: "0.85rem", opacity: 0.7 }}>
            Active vector namespaces
          </p>
        </Card>
      </div>

      <Card title="Quick Actions">
        <div style={{ display: "flex", flexWrap: "wrap", gap: "12px" }}>
          <Link to={ROUTES.UPLOAD}>
            <Button>Upload Document</Button>
          </Link>
          <Link to={ROUTES.DOCUMENTS}>
            <Button variant="secondary">Semantic &amp; Hybrid Search</Button>
          </Link>
          <Link to={ROUTES.CHAT}>
            <Button variant="secondary">Ask AI Assistant</Button>
          </Link>
          <Link to={ROUTES.COLLECTIONS}>
            <Button variant="secondary">Manage Collections</Button>
          </Link>
          {isAdmin && (
            <Link to={ROUTES.ADMIN}>
              <Button variant="secondary">System Diagnostics</Button>
            </Link>
          )}
        </div>
      </Card>
    </div>
  );
}

export default DashboardPage;
