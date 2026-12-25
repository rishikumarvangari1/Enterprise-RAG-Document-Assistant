import { useEffect, useRef, useState } from "react";
import { Check, Copy, FileText, X } from "lucide-react";
import Button from "../common/Button";
import ButtonLink from "../common/ButtonLink";
import StatusBadge from "../common/StatusBadge";
import { formatDateTime, formatFileSize, getFileType } from "../../utils/formatters";
import { ROUTES } from "../../utils/constants";
import "./documents.css";

// A side panel with everything we know about one document.
// document: the document to show. onClose: closes the panel.
function DocumentDetails({ document: doc, onClose }) {
  const closeRef = useRef(null);
  const [copied, setCopied] = useState(false);

  // Move keyboard focus into the panel when it opens.
  useEffect(() => {
    closeRef.current?.focus();
  }, []);

  // Escape closes the panel.
  useEffect(() => {
    const onKey = (event) => {
      if (event.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);

  // The "Copied" label disappears after a moment.
  useEffect(() => {
    if (!copied) return undefined;
    const timer = setTimeout(() => setCopied(false), 1600);
    return () => clearTimeout(timer);
  }, [copied]);

  const copyId = async () => {
    try {
      await navigator.clipboard.writeText(doc.id);
      setCopied(true);
    } catch {
      // Clipboard blocked by the browser: nothing to do.
    }
  };

  return (
    <>
      <div className="drawer-backdrop" onClick={onClose} aria-hidden="true" />
      <aside className="drawer" role="dialog" aria-modal="true" aria-label="Document details">
        <div className="drawer__top">
          <span>Document details</span>
          <button
            ref={closeRef}
            type="button"
            className="drawer__close"
            onClick={onClose}
            aria-label="Close details"
          >
            <X size={18} />
          </button>
        </div>

        <div className="drawer__file">
          <div className="file-icon">
            <FileText size={26} aria-hidden="true" />
          </div>
          <h2 className="drawer__name">{doc.name}</h2>
        </div>

        <dl className="drawer__list">
          <div className="drawer__row">
            <dt>Status</dt>
            <dd><StatusBadge status={doc.status} /></dd>
          </div>
          <div className="drawer__row">
            <dt>File type</dt>
            <dd>{getFileType(doc.name)}</dd>
          </div>
          <div className="drawer__row">
            <dt>Size</dt>
            <dd>{formatFileSize(doc.size)}</dd>
          </div>
          <div className="drawer__row">
            <dt>Text chunks</dt>
            <dd>{doc.totalChunks}</dd>
          </div>
          <div className="drawer__row">
            <dt>Uploaded</dt>
            <dd>{formatDateTime(doc.uploadedAt)}</dd>
          </div>
          <div className="drawer__row">
            <dt>Source</dt>
            <dd>Uploaded from this browser</dd>
          </div>
          <div className="drawer__row">
            <dt>Record ID</dt>
            <dd className="drawer__id">{doc.id}</dd>
          </div>
        </dl>

        <div className="drawer__actions">
          <ButtonLink to={ROUTES.CHAT} variant="primary">
            Ask the assistant
          </ButtonLink>
          <Button variant="on-dark" onClick={copyId}>
            {copied ? <Check size={16} aria-hidden="true" /> : <Copy size={16} aria-hidden="true" />}
            {copied ? "Copied" : "Copy record ID"}
          </Button>
        </div>
      </aside>
    </>
  );
}

export default DocumentDetails;
