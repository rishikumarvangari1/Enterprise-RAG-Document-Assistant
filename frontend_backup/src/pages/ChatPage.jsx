import { useEffect, useState } from "react";
import Card from "../components/common/Card";
import Button from "../components/common/Button";
import ErrorMessage from "../components/common/ErrorMessage";
import StatusBadge from "../components/common/StatusBadge";
import {
  listCollections,
  askRagQuestion,
  extractErrorMessage,
} from "../services/api";

function ChatPage() {
  const [messages, setMessages] = useState([]);
  const [question, setQuestion] = useState("");
  const [topK, setTopK] = useState(5);
  const [collectionId, setCollectionId] = useState("");
  const [collections, setCollections] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    listCollections()
      .then((data) => setCollections(Array.isArray(data) ? data : []))
      .catch(() => {});
  }, []);

  const buildConversationContext = () => {
    const recent = messages.slice(-6);
    return recent
      .map((m) => `${m.role === "user" ? "User" : "Assistant"}: ${m.content}`)
      .join("\n");
  };

  const handleSend = async (e) => {
    e.preventDefault();
    const trimmed = question.trim();
    if (!trimmed) return;

    const context = buildConversationContext();
    setMessages((prev) => [...prev, { role: "user", content: trimmed }]);
    setQuestion("");
    setError("");
    setLoading(true);

    try {
      const payload = {
        question: trimmed,
        topK: Number(topK),
        similarityThreshold: 0.0,
      };
      if (collectionId) payload.collectionId = Number(collectionId);
      if (context) payload.context = context;

      const response = await askRagQuestion(payload);
      setMessages((prev) => [
        ...prev,
        {
          role: "assistant",
          content: response.answer,
          sources: response.sources || [],
          citationIntegrity: response.citationIntegrity,
        },
      ]);
    } catch (err) {
      setError(extractErrorMessage(err, "Failed to generate an answer."));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={{ display: "grid", gap: "16px" }}>
      {error && <ErrorMessage message={error} />}

      <Card title="RAG Settings">
        <div
          style={{
            display: "flex",
            flexWrap: "wrap",
            gap: "12px",
            alignItems: "center",
          }}
        >
          <select
            value={collectionId}
            onChange={(e) => setCollectionId(e.target.value)}
            style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
          >
            <option value="">All collections</option>
            {collections.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>

          <label style={{ fontSize: "0.875rem", display: "flex", gap: "6px", alignItems: "center" }}>
            Top K:
            <input
              type="number"
              min={1}
              max={20}
              value={topK}
              onChange={(e) => setTopK(e.target.value)}
              style={{ width: "64px", padding: "6px 8px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
            />
          </label>

          {messages.length > 0 && (
            <Button variant="secondary" onClick={() => setMessages([])}>
              Clear Conversation
            </Button>
          )}
        </div>
      </Card>

      <div style={{ display: "grid", gap: "12px" }}>
        {messages.map((msg, i) => (
          <Card
            key={i}
            title={msg.role === "user" ? "You" : "AI Assistant"}
          >
            <p style={{ marginTop: 0, whiteSpace: "pre-wrap" }}>{msg.content}</p>
            {msg.citationIntegrity && (
              <div style={{ display: "flex", gap: "8px", alignItems: "center", marginBottom: "8px" }}>
                <StatusBadge
                  status={
                    msg.citationIntegrity.status === "VALID"
                      ? "PROCESSED"
                      : "PROCESSING"
                  }
                />
                <span style={{ fontSize: "0.8rem", opacity: 0.75 }}>
                  Citations: {msg.citationIntegrity.status} ({msg.citationIntegrity.citationCount})
                </span>
              </div>
            )}
            {msg.sources?.length > 0 && (
              <div style={{ display: "grid", gap: "6px", marginTop: "8px" }}>
                {msg.sources.map((src, j) => (
                  <div
                    key={j}
                    style={{
                      padding: "8px 10px",
                      borderRadius: "6px",
                      background: "#f8fafc",
                      border: "1px solid #e2e8f0",
                      fontSize: "0.82rem",
                    }}
                  >
                    <strong>[{src.citationId}]</strong>{" "}
                    {src.metadata?.source || src.metadata?.file_name || src.id}
                    <div style={{ opacity: 0.75, marginTop: "2px" }}>
                      {src.snippet}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Card>
        ))}
      </div>

      <Card>
        <form onSubmit={handleSend} style={{ display: "flex", gap: "12px" }}>
          <input
            type="text"
            required
            placeholder="Ask a question about your uploaded documents..."
            value={question}
            onChange={(e) => setQuestion(e.target.value)}
            style={{
              flex: 1,
              padding: "10px 12px",
              borderRadius: "8px",
              border: "1px solid #cbd5e1",
            }}
          />
          <Button type="submit" loading={loading}>
            Ask
          </Button>
        </form>
      </Card>
    </div>
  );
}

export default ChatPage;
