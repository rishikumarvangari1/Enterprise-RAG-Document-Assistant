import Badge from "./Badge";

// Document status shown in tables. A document is only stored after the
// backend finished processing it, so PROCESSED is the normal value.
const STATUS = {
  PROCESSING: { label: "Processing", tone: "warning" },
  PROCESSED: { label: "Indexed", tone: "success" },
  FAILED: { label: "Failed", tone: "danger" },
};

function StatusBadge({ status }) {
  // An unknown status shows in grey instead of breaking the page.
  const config = STATUS[status] ?? { label: status ?? "Unknown", tone: "neutral" };
  return <Badge tone={config.tone}>{config.label}</Badge>;
}

export default StatusBadge;
