import { useRef, useState } from "react";
import { SendHorizontal } from "lucide-react";
import "./chat.css";

const MAX_LENGTH = 2000;

// onSend(text) is called when the user presses Send or Enter.
// disabled: true while an answer is loading.
function ChatInput({ onSend, disabled = false }) {
  const [text, setText] = useState("");
  const fieldRef = useRef(null);

  // Makes the box grow with the text, up to a maximum height.
  const resize = () => {
    const field = fieldRef.current;
    if (!field) return;
    field.style.height = "auto";
    field.style.height = `${Math.min(field.scrollHeight, 140)}px`;
  };

  const submit = () => {
    const question = text.trim();
    if (!question || disabled) return;
    onSend(question);
    setText("");
    if (fieldRef.current) fieldRef.current.style.height = "auto";
  };

  const handleKeyDown = (event) => {
    // Enter sends. Shift+Enter adds a new line.
    if (event.key === "Enter" && !event.shiftKey) {
      event.preventDefault();
      submit();
    }
  };

  return (
    <>
      <div className="composer__box">
        <textarea
          ref={fieldRef}
          className="composer__field"
          rows={1}
          maxLength={MAX_LENGTH}
          placeholder="Ask about your documents..."
          aria-label="Your question"
          value={text}
          onChange={(event) => {
            setText(event.target.value);
            resize();
          }}
          onKeyDown={handleKeyDown}
        />
        <button
          type="button"
          className="composer__send"
          onClick={submit}
          disabled={!text.trim() || disabled}
          aria-label="Send question"
        >
          <SendHorizontal size={20} aria-hidden="true" />
        </button>
      </div>
      <p className="composer__hint">
        Press Enter to send, Shift+Enter for a new line. Each question is answered
        on its own from your documents.
      </p>
    </>
  );
}

export default ChatInput;
