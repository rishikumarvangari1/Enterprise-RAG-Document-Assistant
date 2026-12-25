import { useEffect, useState } from "react";
import { FolderKanban } from "lucide-react";
import Card from "../components/common/Card";
import Button from "../components/common/Button";
import Loader from "../components/common/Loader";
import ErrorMessage from "../components/common/ErrorMessage";
import EmptyState from "../components/common/EmptyState";
import {
  listCollections,
  createCollection,
  deleteCollection,
  getStoredUser,
  extractErrorMessage,
} from "../services/api";

function CollectionsPage() {
  const user = getStoredUser();
  const isAdmin = user?.role === "ADMIN";
  const [collections, setCollections] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [submitting, setSubmitting] = useState(false);

  const load = async () => {
    setLoading(true);
    setError("");
    try {
      const data = await listCollections();
      setCollections(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(extractErrorMessage(err, "Failed to load collections."));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    let active = true;
    listCollections()
      .then((data) => {
        if (active) setCollections(Array.isArray(data) ? data : []);
      })
      .catch((err) => {
        if (active) setError(extractErrorMessage(err, "Failed to load collections."));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const handleCreate = async (e) => {
    e.preventDefault();
    if (!name.trim()) return;
    setSubmitting(true);
    setError("");
    try {
      await createCollection(name.trim(), description.trim() || null);
      setName("");
      setDescription("");
      await load();
    } catch (err) {
      setError(extractErrorMessage(err, "Failed to create collection."));
    } finally {
      setSubmitting(false);
    }
  };

  const handleDelete = async (id, colName) => {
    if (!window.confirm(`Delete collection "${colName}"?`)) return;
    setError("");
    try {
      await deleteCollection(id);
      await load();
    } catch (err) {
      setError(extractErrorMessage(err, "Failed to delete collection."));
    }
  };

  return (
    <div style={{ display: "grid", gap: "24px" }}>
      {error && <ErrorMessage message={error} onRetry={load} />}

      {isAdmin && (
        <Card title="Create Collection">
          <form onSubmit={handleCreate} style={{ display: "grid", gap: "12px" }}>
            <input
              type="text"
              required
              maxLength={120}
              placeholder="Collection name"
              value={name}
              onChange={(e) => setName(e.target.value)}
              style={{ padding: "10px 12px", borderRadius: "8px", border: "1px solid #cbd5e1" }}
            />
            <input
              type="text"
              maxLength={500}
              placeholder="Optional description"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              style={{ padding: "10px 12px", borderRadius: "8px", border: "1px solid #cbd5e1" }}
            />
            <div>
              <Button type="submit" loading={submitting}>
                Create Collection
              </Button>
            </div>
          </form>
        </Card>
      )}

      <Card title={`Collections (${collections.length})`}>
        {loading ? (
          <Loader text="Loading collections..." />
        ) : collections.length === 0 ? (
          <EmptyState
            icon={FolderKanban}
            title="No collections yet"
            description="Admins can create document collections to organize vectors."
          />
        ) : (
          <div style={{ display: "grid", gap: "12px" }}>
            {collections.map((col) => (
              <div
                key={col.id}
                style={{
                  display: "flex",
                  justifyContent: "space-between",
                  alignItems: "center",
                  padding: "12px 16px",
                  border: "1px solid #e2e8f0",
                  borderRadius: "8px",
                }}
              >
                <div>
                  <strong>{col.name}</strong>
                  <span style={{ marginLeft: "8px", fontSize: "0.8rem", opacity: 0.6 }}>
                    #{col.id}
                  </span>
                  {col.description && (
                    <p style={{ margin: "4px 0 0", fontSize: "0.875rem", opacity: 0.75 }}>
                      {col.description}
                    </p>
                  )}
                </div>
                {isAdmin && (
                  <Button
                    variant="danger"
                    onClick={() => handleDelete(col.id, col.name)}
                  >
                    Delete
                  </Button>
                )}
              </div>
            ))}
          </div>
        )}
      </Card>
    </div>
  );
}

export default CollectionsPage;
