import { useLocation } from "react-router-dom";
import { Menu } from "lucide-react";
import { PAGE_TITLES } from "../../utils/constants";

function Header({ onMenuClick }) {
  // useLocation tells us the current URL, e.g. "/upload"
  const { pathname } = useLocation();
  const title = PAGE_TITLES[pathname] ?? "Page Not Found";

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

      <div className="header__user">
        <span>Workspace User</span>
        <div className="header__avatar">U</div>
      </div>
    </header>
  );
}

export default Header;