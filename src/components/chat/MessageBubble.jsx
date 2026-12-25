import { useEffect, useState } from "react";
import { Check, Copy, FileSearch } from "lucide-react";
import CitationList from "./CitationList";
import { formatRelative } from "../../utils/formatters";
import "./chat.css";

// message: { id, role, text, createdAt, citations?, retrievedDocuments? }
function MessageBubble({ message }) {
  const [copied, setCopied] = useState(false);

  // The "Copied" label disappears after a moment.
  useEffect(() => {
    if (!copied) return undefined;
    const timer = setTimeout(() => setCopied(false), 1600);
    return () => clearTimeout(timer);
  }, [copied]);

  if (message.role === "user") {
    return (
      <div className="msg msg--user">
        <div className="msg__body">
          <div className="msg__bubble">{message.text}</div>
        </div>
      </div>
    );
  }

  const copyAnswer = async () => {
    try {
      await navigator.clipboard.writeText(message.text);
      setCopied(true);
    } catch {
      // Clipboard blocked by the browser: nothing to do.
    }
  };

  const sourceCount = message.retrievedDocuments ?? 0;

  return (
    <div className="msg msg--assistant">
      <div className="msg__avatar" aria-hidden="true">
        <FileSearch size={18} />
      </div>
      <div className="msg__body">
        <div className="msg__bubble">{message.text}</div>
        <div className="msg__meta">
          <span>
            {sourceCount > 0
              ? `Based on ${sourceCount} document ${sourceCount === 1 ? "section" : "sections"}`
              : "No matching document sections"}
          </span>
          <span aria-hidden="true">-</span>
          <span>{formatRelative(message.createdAt)}</span>
          <button type="button" className="msg__copy" onClick={copyAnswer}>
            {copied ? <Check size={13} aria-hidden="true" /> : <Copy size={13} aria-hidden="true" />}
            {copied ? "Copied" : "Copy answer"}
          </button>
        </div>
        <CitationList citations={message.citations} />
      </div>
    </div>
  );
}

export default MessageBubble;
