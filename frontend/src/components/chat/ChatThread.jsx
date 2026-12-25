import { useEffect, useRef } from "react";
import { FileSearch, History, SquarePen } from "lucide-react";
import Button from "../common/Button";
import ErrorMessage from "../common/ErrorMessage";
import MessageBubble from "./MessageBubble";
import ChatInput from "./ChatInput";
import "./chat.css";

// Example questions shown in an empty chat. Clicking one sends it.
const SUGGESTIONS = [
  "Summarize the key points of my documents",
  "What policies are described in the uploaded files?",
  "Which documents mention security requirements?",
];

// The conversation itself: header, messages, error and input.
function ChatThread({
  title,
  localMode = false,
  messages,
  loading,
  busy,
  error,
  onSend,
  onRetry,
  onNewChat,
  onOpenHistory,
}) {
  const listRef = useRef(null);

  // Scroll to the newest message whenever something is added.
  useEffect(() => {
    const list = listRef.current;
    if (list) list.scrollTop = list.scrollHeight;
  }, [messages, loading, error]);

  const isEmpty = messages.length === 0 && !loading;
  const suggestions = localMode ? [] : SUGGESTIONS;

  return (
    <section className="thread" aria-label="Conversation">
      <header className="thread__head">
        <div className="thread__titles" style={{ minWidth: 0 }}>
          <h1 className="thread__title">{title}</h1>
          <p className="thread__subtitle">
            {localMode
              ? "Search extracted text from your uploaded files by keyword"
              : "Answers come only from your uploaded documents"}
          </p>
        </div>
        <div style={{ display: "flex", gap: 8 }}>
          <Button variant="secondary" size="sm" className="thread__history-btn" onClick={onOpenHistory}>
            <History size={15} aria-hidden="true" />
            History
          </Button>
          <Button variant="dark" size="sm" onClick={onNewChat} disabled={isEmpty}>
            <SquarePen size={15} aria-hidden="true" />
            New chat
          </Button>
        </div>
      </header>

      <div className="messages" ref={listRef} aria-live="polite">
        {isEmpty && (
          <div className="welcome">
            <div className="welcome__icon">
              <FileSearch size={28} aria-hidden="true" />
            </div>
            <h2 className="welcome__title">
              {localMode ? "Search your uploaded files" : "Ask anything about your documents"}
            </h2>
            <p>
              {localMode
                ? "Enter a specific word or phrase from your PDF or TXT. Local keyword search finds matching passages; it does not generate AI answers."
                : "The assistant searches your indexed files and answers from what it finds. Every answer lists the sources it used."}
            </p>
            {suggestions.length > 0 && <div className="suggestions">
              {suggestions.map((suggestion) => (
                <button
                  key={suggestion}
                  type="button"
                  className="suggestion"
                  disabled={busy}
                  onClick={() => onSend(suggestion)}
                >
                  {suggestion}
                </button>
              ))}
            </div>}
          </div>
        )}

        {messages.map((message) => (
          <MessageBubble key={message.id} message={message} />
        ))}

        {loading && (
          <div className="msg msg--assistant" role="status">
            <div className="msg__avatar" aria-hidden="true">
              <FileSearch size={18} />
            </div>
            <div className="msg__body">
              <div className="msg__bubble typing">
                <span>Searching your documents</span>
                <span className="typing__dots" aria-hidden="true">
                  <i />
                  <i />
                  <i />
                </span>
              </div>
            </div>
          </div>
        )}
      </div>

      <div className="composer">
        {error && (
          <div className="composer__error">
            <ErrorMessage message={error.message} onRetry={busy ? undefined : onRetry} />
          </div>
        )}
        <ChatInput onSend={onSend} disabled={busy} />
      </div>
    </section>
  );
}

export default ChatThread;
