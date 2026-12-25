import { NavLink } from "react-router-dom";
import {
  LayoutDashboard,
  CloudUpload,
  Files,
  MessageSquareText,
  FileSearch,
  LogOut,
} from "lucide-react";
import { useNavigate } from "react-router-dom";
import useAuth from "../../hooks/useAuth";
import { ROUTES } from "../../utils/constants";
import "./layout.css";

// Each menu item: text, URL and icon.
const NAV_ITEMS = [
  { label: "Dashboard", path: ROUTES.DASHBOARD, icon: LayoutDashboard },
  { label: "Upload", path: ROUTES.UPLOAD, icon: CloudUpload },
  { label: "Documents", path: ROUTES.DOCUMENTS, icon: Files },
  { label: "AI Assistant", path: ROUTES.CHAT, icon: MessageSquareText },
];

// isOpen: is the mobile menu open?  onClose: closes it.
function Sidebar({ isOpen, onClose }) {
  const { user, signOut } = useAuth();
  const navigate = useNavigate();

  const handleSignOut = () => {
    signOut();
    onClose();
    navigate(ROUTES.LOGIN, { replace: true });
  };

  return (
    <>
      <aside className={`sidebar ${isOpen ? "sidebar--open" : ""}`} aria-label="Main navigation">
        <div className="sidebar__brand">
          <div className="sidebar__logo">
            <FileSearch size={22} aria-hidden="true" />
          </div>
          <div>
            <div className="sidebar__name">RAG Assistant</div>
            <div className="sidebar__tag">Enterprise documents</div>
          </div>
        </div>

        <nav className="sidebar__nav">
          {NAV_ITEMS.map(({ label, path, icon: Icon }) => (
            <NavLink
              key={path}
              to={path}
              end={path === ROUTES.DASHBOARD}
              onClick={onClose}
              className={({ isActive }) =>
                `sidebar__link ${isActive ? "sidebar__link--active" : ""}`
              }
            >
              <Icon size={20} aria-hidden="true" />
              <span>{label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="sidebar__footer">
          <div className="sidebar__account">
            <span className="sidebar__email" title={user?.email}>{user?.email}</span>
            <button type="button" className="sidebar__logout" onClick={handleSignOut}>
              <LogOut size={17} aria-hidden="true" />
              <span>Log out</span>
            </button>
          </div>
        </div>
      </aside>

      {/* Dark layer behind the menu on small screens. Clicking it closes the menu. */}
      {isOpen && <div className="sidebar-overlay" onClick={onClose} aria-hidden="true" />}
    </>
  );
}

export default Sidebar;
