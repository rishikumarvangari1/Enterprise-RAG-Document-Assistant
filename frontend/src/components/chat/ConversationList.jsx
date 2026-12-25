import { useState } from "react";
import { Plus, Trash2, X } from "lucide-react";
import Button from "../common/Button";
import { formatRelative } from "../../utils/formatters";
import "./chat.css";

// The list of past conversations on the left of the chat.
// Deleting asks for a second click, so it cannot happen by accident.
function ConversationList({
  conversations,
  activeId,
  onSelect,
  onDelete,
  onNewChat,
  onClose,
  className = "",
}) {
  const [confirmId, setConfirmId] = useState(null);

  return (
    <aside className={`history ${className}`.trim()} aria-label="Conversation history">
      <div className="history__head">
        <h2 className="history__title">History</h2>
        <div style={{ display: "flex", gap: 4 }}>
          <Button variant="secondary" size="sm" onClick={onNewChat}>
            <Plus size={15} aria-hidden="true" />
            New
          </Button>
          <Button variant="ghost" className="btn--icon thread__history-btn" aria-label="Close history" onClick={onClose}>
            <X size={18} aria-hidden="true" />
          </Button>
        </div>
      </div>

      <ul className="history__list">
        {conversations.length === 0 && (
          <li className="history__empty">
            Your conversations will be saved here, in this browser.
          </li>
        )}
        {conversations.map((conversation) => (
          <li
            key={conversation.id}
            className={`history__item ${conversation.id === activeId ? "history__item--active" : ""}`}
          >
            {confirmId === conversation.id ? (
              <div className="history__confirm">
                <span>Delete this chat?</span>
                <Button
                  variant="danger"
                  size="sm"
                  onClick={() => {
                    onDelete(conversation.id);
                    setConfirmId(null);
                  }}
                >
                  Delete
                </Button>
                <Button variant="ghost" size="sm" onClick={() => setConfirmId(null)}>
                  Cancel
                </Button>
              </div>
            ) : (
              <>
                <button
                  type="button"
                  className="history__select"
                  aria-current={conversation.id === activeId}
                  onClick={() => onSelect(conversation.id)}
                >
                  <span className="history__name">{conversation.title}</span>
                  <span className="history__time">{formatRelative(conversation.updatedAt)}</span>
                </button>
                <button
                  type="button"
                  className="history__delete"
                  aria-label={`Delete conversation: ${conversation.title}`}
                  onClick={() => setConfirmId(conversation.id)}
                >
                  <Trash2 size={15} aria-hidden="true" />
                </button>
              </>
            )}
          </li>
        ))}
      </ul>
    </aside>
  );
}

export default ConversationList;
