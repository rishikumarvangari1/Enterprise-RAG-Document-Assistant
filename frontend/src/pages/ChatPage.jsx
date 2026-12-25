import { useEffect, useState } from "react";
import ConversationList from "../components/chat/ConversationList";
import ChatThread from "../components/chat/ChatThread";
import useChat from "../hooks/useChat";
import useAuth from "../hooks/useAuth";
import "../components/chat/chat.css";

function ChatPage() {
  const chat = useChat();
  const { isDemo } = useAuth();
  // On small screens the history is a slide-in panel.
  const [historyOpen, setHistoryOpen] = useState(false);

  useEffect(() => {
    document.title = "AI Assistant | RAG Assistant";
  }, []);

  // Escape closes the history panel.
  useEffect(() => {
    if (!historyOpen) return undefined;
    const onKey = (event) => {
      if (event.key === "Escape") setHistoryOpen(false);
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [historyOpen]);

  const closeHistory = () => setHistoryOpen(false);

  return (
    <div className="chat-shell">
      <div className="chat-page">
        <ConversationList
          className={historyOpen ? "history--open" : ""}
          conversations={chat.conversations}
          activeId={chat.activeId}
          onSelect={(id) => {
            chat.selectConversation(id);
            closeHistory();
          }}
          onDelete={chat.deleteConversation}
          onNewChat={() => {
            chat.newChat();
            closeHistory();
          }}
          onClose={closeHistory}
        />
        {historyOpen && <div className="history-overlay" onClick={closeHistory} aria-hidden="true" />}

        <ChatThread
          title={chat.title}
          localMode={isDemo}
          messages={chat.messages}
          loading={chat.loading}
          busy={chat.busy}
          error={chat.error}
          onSend={chat.sendMessage}
          onRetry={chat.retry}
          onNewChat={chat.newChat}
          onOpenHistory={() => setHistoryOpen(true)}
        />
      </div>
    </div>
  );
}

export default ChatPage;
