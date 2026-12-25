import { useEffect } from "react";
import "./layout.css";

// Page title, subtitle and optional action buttons.
// It also sets the browser tab title.
function PageHeader({ title, subtitle, actions }) {
  useEffect(() => {
    document.title = `${title} | RAG Assistant`;
  }, [title]);

  return (
    <div className="page-head">
      <div>
        <h1 className="page-head__title">{title}</h1>
        {subtitle && <p className="page-head__subtitle">{subtitle}</p>}
      </div>
      {actions}
    </div>
  );
}

export default PageHeader;
