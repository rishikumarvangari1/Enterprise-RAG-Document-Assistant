import { useLocation, useNavigate } from "react-router-dom";
import { Menu, LogOut } from "lucide-react";
import { PAGE_TITLES, ROUTES } from "../../utils/constants";
import { clearAuthSession, getStoredUser } from "../../services/api";

function Header({ onMenuClick }) {
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const user = getStoredUser();
  const title = PAGE_TITLES[pathname] ?? "Page Not Found";
  const label = user?.email || "Workspace User";
  const initial = label.charAt(0).toUpperCase();

  const handleLogout = () => {
    clearAuthSession();
    navigate(ROUTES.LOGIN, { replace: true });
  };

  return (
    <header className="header">
      <div className="header__left">
        <button
          className="header__menu-btn"
          onClick={onMenuClick}
          aria-label="Open menu"
        >
          <Menu size={24} />
        </button>
        <h1 className="header__title">{title}</h1>
      </div>

      <div className="header__user" style={{ gap: "12px" }}>
        <span>{label}</span>
        <div className="header__avatar">{initial}</div>
        <button
          type="button"
          onClick={handleLogout}
          aria-label="Sign out"
          title="Sign out"
          style={{
            background: "none",
            border: "none",
            cursor: "pointer",
            display: "flex",
            alignItems: "center",
            padding: "4px",
            opacity: 0.75,
          }}
        >
          <LogOut size={18} />
        </button>
      </div>
    </header>
  );
}

export default Header;
