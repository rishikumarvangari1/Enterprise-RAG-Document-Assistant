import { useState } from "react";
import { FileText } from "lucide-react";
import Button from "../components/common/Button";
import Card from "../components/common/Card";
import Loader from "../components/common/Loader";
import ErrorMessage from "../components/common/ErrorMessage";
import EmptyState from "../components/common/EmptyState";
import StatusBadge from "../components/common/StatusBadge";

function DashboardPage() {
  const [loading, setLoading] = useState(false);

  const handleClick = () => {
    setLoading(true);
    setTimeout(() => setLoading(false), 2000); // fake 2-second task
  };

  return (
    <div style={{ display: "grid", gap: "24px" }}>
      <Card title="Buttons">
        <div style={{ display: "flex", gap: "12px" }}>
          <Button loading={loading} onClick={handleClick}>
            Click me
          </Button>
          <Button variant="secondary">Secondary</Button>
          <Button variant="danger">Delete</Button>
        </div>
      </Card>

      <Card title="Badges">
        <div style={{ display: "flex", gap: "12px" }}>
          <StatusBadge status="PROCESSED" />
          <StatusBadge status="PROCESSING" />
          <StatusBadge status="FAILED" />
          <StatusBadge status="SOMETHING_NEW" />
        </div>
      </Card>

      <Card title="Loader">
        <Loader text="Loading documents..." />
      </Card>

      <ErrorMessage
        message="Could not reach the server."
        onRetry={() => alert("Retry clicked")}
      />

      <Card title="Empty state">
        <EmptyState
          icon={FileText}
          title="No documents yet"
          description="Upload a PDF or text file to get started."
          action={<Button>Upload document</Button>}
        />
      </Card>
    </div>
  );
}

export default DashboardPage;