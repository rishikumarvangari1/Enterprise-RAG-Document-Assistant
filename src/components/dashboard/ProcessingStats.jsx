import { formatFileSize } from "../../utils/formatters";
import "./dashboard.css";

// Colour for each file type in the split bar.
const TYPE_CLASS = { PDF: "pdf", TXT: "txt" };
const TYPE_COLOR = {
  PDF: "var(--c-forest)",
  TXT: "var(--c-gold)",
  other: "var(--c-subtle)",
};

// stats: result of computeDocumentStats. perDay: result of uploadsPerDay.
function ProcessingStats({ stats, perDay }) {
  const types = Object.entries(stats.byType);
  const maxPerDay = Math.max(...perDay.map((d) => d.count), 1);
  const uploadsThisWeek = perDay.reduce((sum, d) => sum + d.count, 0);

  return (
    <div className="proc">
      <div>
        <h3 className="proc__heading">Documents by type</h3>
        <div className="split-bar" role="img" aria-label="Share of documents by file type">
          {types.map(([type, count]) => (
            <div
              key={type}
              className={`split-bar__part--${TYPE_CLASS[type] ?? "other"}`}
              style={{ width: `${(count / stats.count) * 100}%` }}
            />
          ))}
        </div>
        <ul className="legend">
          {types.map(([type, count]) => (
            <li key={type}>
              <span
                className="legend__dot"
                style={{ background: TYPE_COLOR[type] ?? TYPE_COLOR.other }}
              />
              <span>{type}</span>
              <span className="legend__count">{count}</span>
            </li>
          ))}
        </ul>
        <ul className="proc__facts">
          <li>
            <span>Average chunks per document</span>
            <span>{stats.avgChunks}</span>
          </li>
          <li>
            <span>Average document size</span>
            <span>{formatFileSize(Math.round(stats.totalSize / stats.count))}</span>
          </li>
        </ul>
      </div>

      <div>
        <h3 className="proc__heading">Uploads in the last 7 days ({uploadsThisWeek})</h3>
        <div className="bars" role="img" aria-label="Uploads per day for the last 7 days">
          {perDay.map((day) => (
            <div className="bars__col" key={day.key}>
              <span className="bars__value">{day.count > 0 ? day.count : ""}</span>
              <div
                className={`bars__bar ${day.count > 0 ? "bars__bar--filled" : ""}`}
                style={{ height: `${(day.count / maxPerDay) * 100}%` }}
              />
              <span className="bars__label">{day.label}</span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

export default ProcessingStats;
