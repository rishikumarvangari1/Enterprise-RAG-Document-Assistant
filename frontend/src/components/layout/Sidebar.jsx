import { NavLink } from "react-router-dom";
import {
  LayoutDashboard,
  Upload,
  FileText,
  MessageSquare,
  BrainCircuit,
} from "lucide-react";
import { ROUTES } from "../../utils/constants";

// Each menu item: text, URL, and icon.
const navItems = [
  { label: "Dashboard", path: ROUTES.DASHBOARD, icon: LayoutDashboard },
  { label: "Upload", path: ROUTES.UPLOAD, icon: Upload },
  { label: "Documents", path: ROUTES.DOCUMENTS, icon: FileText },
  { label: "AI Chat", path: ROUTES.CHAT, icon: MessageSquare },
];

// Props: isOpen (is the mobile menu open?) and onClose (function to close it)
function Sidebar({ isOpen, onClose }) {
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

      {/* Dark background behind the menu on mobile. Clicking it closes the menu. */}
      {isOpen && <div className="sidebar-overlay" onClick={onClose} />}
    </>
  );
}

export default Sidebar;