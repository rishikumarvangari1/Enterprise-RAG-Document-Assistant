import { Loader2 } from "lucide-react";
import "./common.css";

// variant: "primary" | "dark" | "secondary" | "ghost" | "danger" | "on-dark"
// size: "md" | "sm"
// loading: shows a spinner and blocks clicks while something is happening
// ...rest: any normal button prop (onClick, aria-label...) passes through
function Button({
  children,
  variant = "primary",
  size = "md",
  loading = false,
  disabled = false,
  className = "",
  type = "button",
  ...rest
}) {
  return (
    <button
      type={type}
      className={`btn btn--${variant} btn--${size} ${className}`.trim()}
      disabled={disabled || loading}
      {...rest}
    >
      {loading && <Loader2 size={16} className="spin" aria-hidden="true" />}
      {children}
    </button>
  );
}

export default Button;
