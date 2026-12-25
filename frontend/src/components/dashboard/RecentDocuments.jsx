import { FileText } from "lucide-react";
import StatusBadge from "../common/StatusBadge";
import { formatDate, formatFileSize } from "../../utils/formatters";
import "./dashboard.css";
import "../documents/documents.css";

// documents: the newest documents (the page decides how many to pass)
function RecentDocuments({ documents }) {
  return (
    <ul className="recent">
      {documents.map((doc) => (
        <li key={doc.id} className="recent__item">
          <div className="file-icon">
            <FileText size={20} aria-hidden="true" />
          </div>
          <div className="recent__info">
            <div className="recent__name" title={doc.name}>
              {doc.name}
            </div>
            <div className="recent__meta">
              {formatFileSize(doc.size)} - {doc.totalChunks} chunks - {formatDate(doc.uploadedAt)}
            </div>
          </div>
          <div className="recent__badges">
            <StatusBadge status={doc.status} />
          </div>
        </li>
      ))}
    </ul>
  );
}

export default RecentDocuments;
