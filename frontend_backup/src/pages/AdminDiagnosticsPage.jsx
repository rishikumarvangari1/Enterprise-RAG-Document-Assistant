import { useEffect, useState } from "react";
import Card from "../components/common/Card";
import Button from "../components/common/Button";
import Loader from "../components/common/Loader";
import ErrorMessage from "../components/common/ErrorMessage";
import StatusBadge from "../components/common/StatusBadge";
import {
  getDiagnostics,
  getEmbeddingMetrics,
  getRetrievalMetrics,
  getVectorIntegrity,
  getVectorIndexPerformance,
  extractErrorMessage,
} from "../services/api";

function AdminDiagnosticsPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [data, setData] = useState({});

  const loadAll = async () => {
    setLoading(true);
    setError("");
    try {
      const [diagnostics, embeddings, retrieval, integrity, indexPerf] =
        await Promise.all([
          getDiagnostics(),
          getEmbeddingMetrics(),
          getRetrievalMetrics(),
          getVectorIntegrity(),
          getVectorIndexPerformance(),
        ]);
      setData({ diagnostics, embeddings, retrieval, integrity, indexPerf });
    } catch (err) {
      setError(
        extractErrorMessage(
          err,
          "Admin diagnostics require ADMIN authorization."
        )
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    let active = true;
    Promise.all([
      getDiagnostics(),
      getEmbeddingMetrics(),
      getRetrievalMetrics(),
      getVectorIntegrity(),
      getVectorIndexPerformance(),
    ])
      .then(([diagnostics, embeddings, retrieval, integrity, indexPerf]) => {
        if (!active) return;
        setData({ diagnostics, embeddings, retrieval, integrity, indexPerf });
      })
      .catch((err) => {
        if (!active) return;
        setError(
          extractErrorMessage(
            err,
            "Admin diagnostics require ADMIN authorization."
          )
        );
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  if (loading) {
    return <Loader text="Loading admin diagnostics..." />;
  }

  return (
    <div style={{ display: "grid", gap: "20px" }}>
      <div style={{ display: "flex", justifyContent: "flex-end" }}>
        <Button variant="secondary" onClick={loadAll}>
          Refresh Metrics
        </Button>
      </div>

      {error && <ErrorMessage message={error} onRetry={loadAll} />}

      {data.diagnostics && (
        <Card title="Database &amp; Vector Store Diagnostics">
          <div style={{ display: "flex", gap: "10px", alignItems: "center", marginBottom: "8px" }}>
            <StatusBadge
              status={data.diagnostics.status === "UP" ? "PROCESSED" : "FAILED"}
            />
            <strong>{data.diagnostics.status}</strong>
          </div>
          <p style={{ margin: "4px 0" }}>
            Database: {data.diagnostics.databaseName || "—"} • Documents:{" "}
            {data.diagnostics.documentCount ?? 0}
          </p>
          <p style={{ margin: "4px 0", opacity: 0.75 }}>
            Configured dims: {data.diagnostics.configuredDimensions} • Actual
            dims: {data.diagnostics.actualDimensions ?? "—"}
          </p>
          <p style={{ margin: "4px 0", fontSize: "0.875rem" }}>
            {data.diagnostics.message}
          </p>
        </Card>
      )}

      {data.integrity && (
        <Card title="Vector Integrity">
          <p style={{ margin: "4px 0" }}>
            Status: <strong>{data.integrity.status}</strong> • Total Vectors:{" "}
            {data.integrity.totalVectors}
          </p>
          <p style={{ margin: "4px 0", fontSize: "0.875rem", opacity: 0.8 }}>
            Null: {data.integrity.nullEmbeddings} • Dim mismatches:{" "}
            {data.integrity.dimensionMismatches} • Zero-magnitude:{" "}
            {data.integrity.zeroMagnitudeVectors}
          </p>
        </Card>
      )}

      {data.embeddings && (
        <Card title="Embedding Metrics">
          <p style={{ margin: "4px 0" }}>
            Total Requests: {data.embeddings.totalRequests} • Success:{" "}
            {data.embeddings.successfulRequests} • Failed:{" "}
            {data.embeddings.failedRequests}
          </p>
          <p style={{ margin: "4px 0", fontSize: "0.875rem", opacity: 0.8 }}>
            Vectors generated: {data.embeddings.generatedVectors} • Cache hits:{" "}
            {data.embeddings.cacheHits} • Avg latency:{" "}
            {Number(data.embeddings.averageDurationMillis || 0).toFixed(2)} ms
          </p>
        </Card>
      )}

      {data.retrieval && (
        <Card title="Retrieval Metrics">
          <p style={{ margin: "4px 0" }}>
            Total Requests: {data.retrieval.totalRequests} • Success:{" "}
            {data.retrieval.successfulRequests} • Failed:{" "}
            {data.retrieval.failedRequests}
          </p>
          <p style={{ margin: "4px 0", fontSize: "0.875rem", opacity: 0.8 }}>
            Avg latency:{" "}
            {Number(data.retrieval.averageDurationMillis || 0).toFixed(2)} ms
          </p>
        </Card>
      )}

      {data.indexPerf && (
        <Card title={`Vector Index Performance (${data.indexPerf.indexCount})`}>
          <p style={{ margin: "4px 0" }}>
            Status: <strong>{data.indexPerf.status}</strong> • Total Size:{" "}
            {data.indexPerf.totalIndexSizeBytes} bytes
          </p>
        </Card>
      )}
    </div>
  );
}

export default AdminDiagnosticsPage;
