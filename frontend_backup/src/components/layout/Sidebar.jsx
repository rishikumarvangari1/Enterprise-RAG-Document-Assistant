import { NavLink } from "react-router-dom";
import {
  LayoutDashboard,
  Upload,
  Search,
  FolderKanban,
  MessageSquare,
  Activity,
  BrainCircuit,
} from "lucide-react";
import { ROUTES } from "../../utils/constants";
import { getStoredUser } from "../../services/api";

function Sidebar({ isOpen, onClose }) {
  const user = getStoredUser();
  const isAdmin = user?.role === "ADMIN";

  const navItems = [
    { label: "Dashboard", path: ROUTES.DASHBOARD, icon: LayoutDashboard },
    { label: "Upload", path: ROUTES.UPLOAD, icon: Upload },
    { label: "Search", path: ROUTES.DOCUMENTS, icon: Search },
    { label: "Collections", path: ROUTES.COLLECTIONS, icon: FolderKanban },
    { label: "AI Chat", path: ROUTES.CHAT, icon: MessageSquare },
    ...(isAdmin
      ? [{ label: "Diagnostics", path: ROUTES.ADMIN, icon: Activity }]
      : []),
  ];

  return (
    <>
      <aside className={`sidebar ${isOpen ? "sidebar--open" : ""}`}>
        <div className="sidebar__brand">
          <BrainCircuit size={26} />
          <span>RAG Assistant</span>
        </div>

        <nav className="sidebar__nav">
          {navItems.map(({ label, path, icon: Icon }) => (
            <NavLink
              key={path}
              to={path}
              end={path === ROUTES.DASHBOARD}
              onClick={onClose}
              className={({ isActive }) =>
                `sidebar__link ${isActive ? "sidebar__link--active" : ""}`
              }
            >
              <Icon size={20} />
              <span>{label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="sidebar__footer">Enterprise Document Assistant</div>
      </aside>

      {isOpen && <div className="sidebar-overlay" onClick={onClose} />}
    </>
  );
}

export default Sidebar;
