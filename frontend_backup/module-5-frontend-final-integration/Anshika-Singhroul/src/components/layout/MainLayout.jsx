import { useState } from "react";
import { Outlet } from "react-router-dom";
import Sidebar from "./Sidebar";
import Header from "./Header";
import "./layout.css";

function MainLayout() {
  // State: is the sidebar open on mobile? false = closed.
  const [sidebarOpen, setSidebarOpen] = useState(false);

  return (
    <div className="layout">
      <Sidebar
        isOpen={sidebarOpen}
        onClose={() => setSidebarOpen(false)}
      />

      <div className="layout__main">
        <Header onMenuClick={() => setSidebarOpen(true)} />
        <main className="layout__content">
          {/* Outlet = the place where the current page appears */}
          <Outlet />
        </main>
      </div>
    </div>
  );
}

export default MainLayout;