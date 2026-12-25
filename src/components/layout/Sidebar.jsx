import { NavLink } from "react-router-dom";
import {
  LayoutDashboard,
  CloudUpload,
  Files,
  MessageSquareText,
  FileSearch,
  RefreshCw,
} from "lucide-react";
import useBackendHealth from "../../hooks/useBackendHealth";
import { formatRelative } from "../../utils/formatters";
import { ROUTES } from "../../utils/constants";
import "./layout.css";

// Each menu item: text, URL and icon.
const NAV_ITEMS = [
  { label: "Dashboard", path: ROUTES.DASHBOARD, icon: LayoutDashboard },
  { label: "Upload", path: ROUTES.UPLOAD, icon: CloudUpload },
  { label: "Documents", path: ROUTES.DOCUMENTS, icon: Files },
  { label: "AI Assistant", path: ROUTES.CHAT, icon: MessageSquareText },
];

const STATUS_TEXT = {
  checking: "Checking backend...",
  online: "Backend connected",
  offline: "Backend unreachable",
};

// Small connection indicator at the bottom of the sidebar.
function SidebarStatus() {
  const { status, checkedAt, recheck } = useBackendHealth();

  const detail = checkedAt
    ? `Checked ${formatRelative(checkedAt)}`
    : "Contacting the server";

  return (
    <div className="status-card">
      <div className="status-card__row">
        <span className={`status-dot status-dot--${status}`} aria-hidden="true" />
        <span className="status-card__label">{STATUS_TEXT[status]}</span>
        <button
          type="button"
          className="status-card__refresh"
          onClick={recheck}
          disabled={status === "checking"}
          aria-label="Check connection again"
        >
          <RefreshCw size={15} className={status === "checking" ? "spin" : ""} />
        </button>
      </div>
      <p className="status-card__detail">{detail}</p>
    </div>
  );
}

// isOpen: is the mobile menu open?  onClose: closes it.
function Sidebar({ isOpen, onClose }) {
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
          <SidebarStatus />
        </div>
      </aside>

      {/* Dark layer behind the menu on small screens. Clicking it closes the menu. */}
      {isOpen && <div className="sidebar-overlay" onClick={onClose} aria-hidden="true" />}
    </>
  );
}

export default Sidebar;
