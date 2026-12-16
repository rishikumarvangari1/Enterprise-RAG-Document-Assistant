import { Inbox } from "lucide-react";
import "./common.css";

// icon is passed as a component (e.g. FileText), not as <FileText />
function EmptyState({
  icon: Icon = Inbox,
  title,
  description,
  action,
}) {
  return (
    <div className="empty-state">
      <Icon size={48} className="empty-state__icon" />
      <h3 className="empty-state__title">{title}</h3>
      {description && <p>{description}</p>}
      {action && <div className="empty-state__action">{action}</div>}
    </div>
  );
}

export default EmptyState;