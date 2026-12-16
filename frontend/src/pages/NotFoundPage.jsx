import { Link } from "react-router-dom";
import { ROUTES } from "../utils/constants.js";
function NotFoundPage() {
  return (
    <div>
      <h2 className="page-title">404: Page not found</h2>
      <p className="page-subtitle">
        The page you are looking for does not exist.
      </p>
      <Link to={ROUTES.DASHBOARD} style={{ color: "var(--color-primary)" }}>
        Go back to Dashboard
      </Link>
    </div>
  );
}

export default NotFoundPage;
