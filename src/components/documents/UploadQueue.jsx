import { CheckCircle2, CircleAlert, FileText, RotateCcw, X } from "lucide-react";
import Button from "../common/Button";
import { formatFileSize } from "../../utils/formatters";
import "./documents.css";

// One line of text (and sometimes a progress bar) for each status.
function ItemStatus({ item }) {
  switch (item.status) {
    case "ready":
      return <p className="queue__meta">{formatFileSize(item.size)} - ready to upload</p>;
    case "queued":
      return <p className="queue__meta">{formatFileSize(item.size)} - waiting in the queue</p>;
    case "uploading":
      return (
        <>
          <p className="queue__meta">Uploading... {item.progress}%</p>
          <div className="progress" role="progressbar" aria-valuenow={item.progress} aria-valuemin={0} aria-valuemax={100}>
            <div className="progress__fill" style={{ width: `${item.progress}%` }} />
          </div>
        </>
      );
    case "processing":
      return (
        <>
          <p className="queue__meta">
            Processing: extracting text, splitting into chunks and creating embeddings...
          </p>
          <div className="progress" role="progressbar" aria-label="Processing">
            <div className="progress__fill progress__fill--indeterminate" />
          </div>
        </>
      );
    case "done":
      return (
        <p className="queue__meta queue__meta--success queue__meta--row">
          <CheckCircle2 size={15} aria-hidden="true" />
          Indexed as {item.document?.totalChunks} chunks
        </p>
      );
    case "failed":
    case "rejected":
      return (
        <p className="queue__meta queue__meta--error queue__meta--row">
          <CircleAlert size={15} aria-hidden="true" />
          {item.error}
        </p>
      );
    default:
      return null;
  }
}

// items: the upload queue. onRetry(id) and onRemove(id) are optional actions.
function UploadQueue({ items, onRetry, onRemove }) {
  return (
    <ul className="queue">
      {items.map((item) => {
        const working = item.status === "uploading" || item.status === "processing";
        return (
          <li className="queue__item" key={item.id}>
            <div className="file-icon">
              <FileText size={22} aria-hidden="true" />
            </div>
            <div className="queue__info">
              <div className="queue__name" title={item.name}>
                {item.name}
              </div>
              <ItemStatus item={item} />
            </div>
            <div className="queue__actions">
              {item.status === "failed" && (
                <Button variant="secondary" size="sm" onClick={() => onRetry(item.id)}>
                  <RotateCcw size={14} aria-hidden="true" />
                  Retry
                </Button>
              )}
              {!working && (
                <Button
                  variant="ghost"
                  className="btn--icon"
                  aria-label={`Remove ${item.name}`}
                  onClick={() => onRemove(item.id)}
                >
                  <X size={18} aria-hidden="true" />
                </Button>
              )}
            </div>
          </li>
        );
      })}
    </ul>
  );
}

export default UploadQueue;
