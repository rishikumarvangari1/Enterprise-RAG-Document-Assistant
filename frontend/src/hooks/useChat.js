import { useContext } from "react";
import { ChatContext } from "../context/chatContext";

// Returns the chat state and actions:
// { conversations, activeId, messages, title, loading, busy, error,
//   sendMessage, retry, newChat, selectConversation, deleteConversation }
function useChat() {
  return useContext(ChatContext);
}

export default useChat;
