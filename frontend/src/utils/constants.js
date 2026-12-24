// All page URLs live here. If a URL changes, we only edit this file.
export const ROUTES = {
  LOGIN: "/login",
  DASHBOARD: "/",
  UPLOAD: "/upload",
  DOCUMENTS: "/documents",
  COLLECTIONS: "/collections",
  CHAT: "/chat",
  ADMIN: "/admin",
};

// The Header shows a title based on the current URL.
export const PAGE_TITLES = {
  [ROUTES.DASHBOARD]: "Dashboard",
  [ROUTES.UPLOAD]: "Upload Documents",
  [ROUTES.DOCUMENTS]: "Search & Explore",
  [ROUTES.COLLECTIONS]: "Collections",
  [ROUTES.CHAT]: "AI Assistant",
  [ROUTES.ADMIN]: "System Diagnostics",
};
