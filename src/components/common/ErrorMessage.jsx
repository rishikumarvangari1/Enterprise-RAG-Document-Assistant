import { AlertCircle } from "lucide-react";
import Button from "./Button";
import "./common.css";

// onRetry is optional. When given, a "Try again" button appears.
function ErrorMessage({ message, onRetry }) {
  if (!message) return null; // nothing to show, so render nothing

  return (
    <div className="alert" role="alert">
      <AlertCircle size={20} aria-hidden="true" />
      <span className="alert__text">{message}</span>
      {onRetry && (
        <Button variant="secondary" size="sm" onClick={onRetry}>
          Try again
        </Button>
      )}
    </div>
  );
}

export default ErrorMessage;
