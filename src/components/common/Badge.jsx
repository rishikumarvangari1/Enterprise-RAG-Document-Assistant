import "./common.css";

// tone: "success" | "warning" | "danger" | "neutral" | "gold"
function Badge({ tone = "neutral", children }) {
  return <span className={`badge badge--${tone}`}>{children}</span>;
}

export default Badge;
