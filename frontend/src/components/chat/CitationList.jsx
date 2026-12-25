import { FileText } from "lucide-react";
import Badge from "../common/Badge";
import "./chat.css";

// One source passage the answer was based on.
function Citation({ citation }) {
  return (
    <li className="source">
      <div className="source__head">
        <FileText size={16} aria-hidden="true" />
        <span className="source__name">{citation.documentName}</span>
        {/* Only PDFs have page numbers. Text files show "Text file". */}
        {citation.page !== null ? (
          <Badge tone="gold">Page {citation.page}</Badge>
        ) : (
          <Badge tone="neutral">Text file</Badge>
        )}
      </div>
      {citation.snippet && <p className="source__snippet">{citation.snippet}</p>}
    </li>
  );
}

// citations: array of { id, documentName, page, snippet }
function CitationList({ citations }) {
  if (!citations || citations.length === 0) return null;

  return (
    <div className="sources">
      <h4 className="sources__title">Sources ({citations.length})</h4>
      <ul className="sources__list">
        {citations.map((citation, index) => (
          <Citation key={`${citation.id}-${index}`} citation={citation} />
        ))}
      </ul>
    </div>
  );
}

export default CitationList;
