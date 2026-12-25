import { Inbox } from "lucide-react";
import "./common.css";

// icon is passed as a component (for example FileText), not as <FileText />
function EmptyState({ icon: Icon = Inbox, title, description, action }) {
  return (
    <div className="empty-state">
      <div className="empty-state__icon">
        <Icon size={28} aria-hidden="true" />
      </div>
      <h3 className="empty-state__title">{title}</h3>
      {description && <p className="empty-state__text">{description}</p>}
      {action && <div className="empty-state__action">{action}</div>}
    </div>
  );
}

export default EmptyState;
