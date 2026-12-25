import { CircleAlert, CircleCheck, MessageSquareText } from "lucide-react";
import { formatRelative } from "../../utils/formatters";
import "./dashboard.css";

// How each kind of event is described and drawn.
const EVENT_TYPES = {
  upload_success: {
    icon: CircleCheck,
    tone: "success",
    text: (e) => `Indexed ${e.name} (${e.chunks} chunks)`,
  },
  upload_failed: {
    icon: CircleAlert,
    tone: "danger",
    text: (e) => `Upload failed: ${e.name}`,
  },
  question: {
    icon: MessageSquareText,
    tone: "default",
    text: (e) => `Asked: ${e.text}`,
  },
};

// events: the activity log, newest first.
function ActivityFeed({ events }) {
  return (
    <ul className="feed">
      {events.map((event) => {
        const type = EVENT_TYPES[event.type];
        if (!type) return null;
        const Icon = type.icon;
        return (
          <li className="feed__item" key={event.id}>
            <span className={`feed__icon feed__icon--${type.tone}`}>
              <Icon size={17} aria-hidden="true" />
            </span>
            <div className="feed__body">
              <div className="feed__text">{type.text(event)}</div>
              <div className="feed__time">{formatRelative(event.at)}</div>
            </div>
          </li>
        );
      })}
    </ul>
  );
}

export default ActivityFeed;
