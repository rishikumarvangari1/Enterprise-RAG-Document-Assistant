import { Loader2 } from "lucide-react";
import "./common.css";

// variant: "primary" | "secondary" | "danger"
// loading: shows a spinner and blocks clicks while something is happening
// ...rest: any other normal button props (onClick, type, etc.) pass through
function Button({
  children,
  variant = "primary",
  loading = false,
  disabled = false,
  ...rest
}) {
  return (
    <button
      className={`btn btn--${variant}`}
      disabled={disabled || loading}
      {...rest}
    >
      {loading && <Loader2 size={16} className="spin" />}
      {children}
    </button>
  );
}

export default Button;