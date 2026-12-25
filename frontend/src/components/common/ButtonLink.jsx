import { Link } from "react-router-dom";
import "./common.css";

// A link (navigates to another page) that looks like a Button.
function ButtonLink({
  to,
  children,
  variant = "primary",
  size = "md",
  className = "",
  ...rest
}) {
  return (
    <Link
      to={to}
      className={`btn btn--${variant} btn--${size} ${className}`.trim()}
      {...rest}
    >
      {children}
    </Link>
  );
}

export default ButtonLink;
