import { useEffect, useState } from "react";
import { Outlet } from "react-router-dom";
import { Menu } from "lucide-react";
import Sidebar from "./Sidebar";
import "./layout.css";

// The frame around every page: sidebar, mobile top bar and the page content.
function MainLayout() {
  // Is the sidebar open on small screens?
  const [sidebarOpen, setSidebarOpen] = useState(false);

  // Escape closes the mobile menu.
  useEffect(() => {
    if (!sidebarOpen) return undefined;
    const onKey = (event) => {
      if (event.key === "Escape") setSidebarOpen(false);
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [sidebarOpen]);

  return (
    <div className="layout">
      <Sidebar isOpen={sidebarOpen} onClose={() => setSidebarOpen(false)} />

      <header className="topbar">
        <button
          type="button"
          className="topbar__menu"
          onClick={() => setSidebarOpen(true)}
          aria-label="Open menu"
        >
          <Menu size={22} />
        </button>
        <span className="topbar__name">RAG Assistant</span>
      </header>

      <main className="main">
        <div className="main__inner">
          {/* Outlet = the place where the current page appears */}
          <Outlet />
        </div>
      </main>
    </div>
  );
}

export default MainLayout;
