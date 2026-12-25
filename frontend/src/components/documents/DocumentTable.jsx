import { ChevronRight, FileText } from "lucide-react";
import StatusBadge from "../common/StatusBadge";
import { formatDate, formatFileSize, getFileType } from "../../utils/formatters";
import "./documents.css";

// documents: array of { id, name, size, totalChunks, status, uploadedAt }
// selectedId: the document whose details are open
// onSelect(id): called when a row is clicked
function DocumentTable({ documents, selectedId, onSelect }) {
  return (
    <div className="table-wrap">
      <table className="doc-table">
        <thead>
          <tr>
            <th scope="col">Name</th>
            <th scope="col" className="col-size">Size</th>
            <th scope="col" className="col-chunks">Chunks</th>
            <th scope="col">Uploaded</th>
            <th scope="col">Status</th>
            <th scope="col">
              <span className="sr-only">Open details</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {documents.map((doc) => (
            <tr
              key={doc.id}
              aria-selected={doc.id === selectedId}
              onClick={() => onSelect(doc.id)}
            >
              <td>
                <button
                  type="button"
                  className="doc-table__name"
                  onClick={(event) => {
                    event.stopPropagation(); // the row click would fire twice
                    onSelect(doc.id);
                  }}
                >
                  <span className="file-icon">
                    <FileText size={20} aria-hidden="true" />
                  </span>
                  <span className="doc-table__name-text">
                    <span className="doc-table__title" title={doc.name}>
                      {doc.name}
                    </span>
                    <span className="doc-table__type">{getFileType(doc.name)}</span>
                  </span>
                </button>
              </td>
              <td className="doc-table__muted col-size">{formatFileSize(doc.size)}</td>
              <td className="doc-table__muted col-chunks">{doc.totalChunks}</td>
              <td className="doc-table__muted">{formatDate(doc.uploadedAt)}</td>
              <td>
                <StatusBadge status={doc.status} />
              </td>
              <td>
                <ChevronRight size={18} className="doc-table__chevron" aria-hidden="true" />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export default DocumentTable;
