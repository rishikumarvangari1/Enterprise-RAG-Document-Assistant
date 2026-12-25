import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom";
import MainLayout from "./components/layout/MainLayout";
import LoginPage from "./pages/LoginPage";
import DashboardPage from "./pages/DashboardPage";
import UploadPage from "./pages/UploadPage";
import DocumentsPage from "./pages/DocumentsPage";
import CollectionsPage from "./pages/CollectionsPage";
import ChatPage from "./pages/ChatPage";
import AdminDiagnosticsPage from "./pages/AdminDiagnosticsPage";
import NotFoundPage from "./pages/NotFoundPage";
import { ROUTES } from "./utils/constants";
import { getStoredToken } from "./services/api";

function ProtectedRoute({ children }) {
  const token = getStoredToken();
  return token ? children : <Navigate to={ROUTES.LOGIN} replace />;
}

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path={ROUTES.LOGIN} element={<LoginPage />} />
        <Route
          element={
            <ProtectedRoute>
              <MainLayout />
            </ProtectedRoute>
          }
        >
          <Route path={ROUTES.DASHBOARD} element={<DashboardPage />} />
          <Route path={ROUTES.UPLOAD} element={<UploadPage />} />
          <Route path={ROUTES.DOCUMENTS} element={<DocumentsPage />} />
          <Route path={ROUTES.COLLECTIONS} element={<CollectionsPage />} />
          <Route path={ROUTES.CHAT} element={<ChatPage />} />
          <Route path={ROUTES.ADMIN} element={<AdminDiagnosticsPage />} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}

export default App;
