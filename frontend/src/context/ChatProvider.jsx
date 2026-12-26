import { useEffect, useState } from "react";
import { ChatContext } from "./chatContext";
import { askQuestion } from "../api/chatApi";
import { searchLocalDocuments } from "../api/localDocumentSearch";
import { logActivity } from "../api/activityLog";
import { readJSON, storageKey, writeJSON } from "../utils/storage";
import { truncate } from "../utils/formatters";
import { uid } from "../utils/ids";
import useAuth from "../hooks/useAuth";

const KEY = storageKey("conversations");
const MAX_CONVERSATIONS = 30;
const MAX_MESSAGES = 200;

// A conversation: { id, title, createdAt, updatedAt, messages[] }
// A message: { id, role: "user" | "assistant", text, createdAt,
//              citations?, retrievedDocuments? }
//
// Lives at the top of the app, so an answer that is still loading is not lost
// when the user visits another page.
function ChatProvider({ children }) {
  const { isDemo } = useAuth();
  const [conversations, setConversations] = useState(() => readJSON(KEY, []));
  const [activeId, setActiveId] = useState(() => readJSON(KEY, [])[0]?.id ?? null);
  const [pending, setPending] = useState(null); // { conversationId } while waiting
  const [error, setError] = useState(null); // { conversationId, message, question }

  // Save the history whenever it changes.
  useEffect(() => {
    writeJSON(KEY, conversations);
  }, [conversations]);

  const addMessage = (conversationId, message) =>
    setConversations((prev) =>
      prev.map((c) =>
        c.id === conversationId
          ? {
              ...c,
              updatedAt: message.createdAt,
              messages: [...c.messages, message].slice(-MAX_MESSAGES),
            }
          : c
      )
    );

  const formatConversationContext = (messages = []) => {
    if (!Array.isArray(messages) || messages.length === 0) return "";
    return messages
      .slice(-4)
      .filter((msg) => typeof msg?.text === "string" && msg.text.trim())
      .map((msg) => `${msg.role === "user" ? "User" : "Assistant"}: ${msg.text.trim()}`)
      .join("\n")
      .slice(0, 2000);
  };

  // Sends the question to the backend and stores the answer.
  const requestAnswer = async (conversationId, question, conversationContext = "") => {
    setPending({ conversationId });
    setError(null);
    try {
      const result = isDemo
        ? await searchLocalDocuments(question)
        : await askQuestion(question, conversationContext);
      addMessage(conversationId, {
        id: uid(),
        role: "assistant",
        text: result.answer,
        createdAt: Date.now(),
        citations: result.citations,
        retrievedDocuments: result.retrievedDocuments,
      });
    } catch (err) {
      setError({ conversationId, message: err.message, question, conversationContext });
    } finally {
      setPending(null);
    }
  };

  const sendMessage = (question) => {
    const text = question.trim();
    if (!text || pending) return;

    const now = Date.now();
    const userMessage = { id: uid(), role: "user", text, createdAt: now };
    const existing = conversations.find((c) => c.id === activeId);
    const conversationContext = existing ? formatConversationContext(existing.messages) : "";
    const conversationId = existing ? existing.id : uid();

    if (existing) {
      addMessage(conversationId, userMessage);
    } else {
      const created = {
        id: conversationId,
        title: truncate(text, 48),
        createdAt: now,
        updatedAt: now,
        messages: [userMessage],
      };
      setConversations((prev) => [created, ...prev].slice(0, MAX_CONVERSATIONS));
      setActiveId(conversationId);
    }

    logActivity("question", { text: truncate(text, 80) });
    requestAnswer(conversationId, text, conversationContext);
  };

  // Asks the last failed question again (it is already in the conversation).
  const retry = () => {
    if (error && !pending) {
      requestAnswer(error.conversationId, error.question, error.conversationContext ?? "");
    }
  };

  const newChat = () => setActiveId(null);

  const selectConversation = (id) => setActiveId(id);

  const deleteConversation = (id) => {
    const remaining = conversations.filter((c) => c.id !== id);
    setConversations(remaining);
    if (activeId === id) setActiveId(remaining[0]?.id ?? null);
  };

  const active = conversations.find((c) => c.id === activeId) ?? null;

  const value = {
    conversations,
    activeId: active ? active.id : null,
    messages: active ? active.messages : [],
    title: active ? active.title : "New conversation",
    // "loading" is true only for the conversation that is waiting for its answer
    loading: Boolean(pending) && pending.conversationId === active?.id,
    // while any answer is loading, new questions are blocked
    busy: Boolean(pending),
    error: error && error.conversationId === active?.id ? error : null,
    sendMessage,
    retry,
    newChat,
    selectConversation,
    deleteConversation,
  };

  return <ChatContext.Provider value={value}>{children}</ChatContext.Provider>;
}

export default ChatProvider;
