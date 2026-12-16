import "./common.css";

// PLACEHOLDER status names. We will update this map once we see
// what status values the real backend returns.
const STATUS_STYLES = {
  PROCESSING: { label: "Processing", style: "warning" },
  PROCESSED: { label: "Processed", style: "success" },
  FAILED: { label: "Failed", style: "danger" },
};

function StatusBadge({ status }) {
  // If the backend sends a status we don't know, show it in grey
  // instead of crashing.
  const config = STATUS_STYLES[status] ?? {
    label: status ?? "Unknown",
    style: "neutral",
  };

  return <span className={`badge badge--${config.style}`}>{config.label}</span>;
}

export default StatusBadge;