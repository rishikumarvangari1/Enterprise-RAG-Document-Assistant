import { AlertCircle } from "lucide-react";
import Button from "./Button";
import "./common.css";

// onRetry is optional. If given, a "Try again" button appears.
function ErrorMessage({ message, onRetry }) {
  if (!message) return null; // nothing to show, so render nothing

  return (
    <div className="error-message" role="alert">
      <AlertCircle size={20} />
      <span className="error-message__text">{message}</span>
      {onRetry && (
        <Button variant="secondary" onClick={onRetry}>
          Try again
        </Button>
      )}
    </div>
  );
}

export default ErrorMessage;