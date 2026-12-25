import { BrowserRouter, Routes, Route } from "react-router-dom";
import MainLayout from "./components/layout/MainLayout";
import UploadProvider from "./context/UploadProvider";
import ChatProvider from "./context/ChatProvider";
import AuthProvider from "./context/AuthProvider";
import DashboardPage from "./pages/DashboardPage";
import UploadPage from "./pages/UploadPage";
import DocumentsPage from "./pages/DocumentsPage";
import ChatPage from "./pages/ChatPage";
import LoginPage from "./pages/LoginPage";
import NotFoundPage from "./pages/NotFoundPage";
import RequireAuth from "./components/auth/RequireAuth";
import { ROUTES } from "./utils/constants";

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        {/* These providers keep background work alive while the user navigates. */}
        <UploadProvider>
          <ChatProvider>
            <Routes>
              <Route path={ROUTES.LOGIN} element={<LoginPage />} />
              <Route element={<RequireAuth />}>
                <Route element={<MainLayout />}>
                  <Route path={ROUTES.DASHBOARD} element={<DashboardPage />} />
                  <Route path={ROUTES.UPLOAD} element={<UploadPage />} />
                  <Route path={ROUTES.DOCUMENTS} element={<DocumentsPage />} />
                  <Route path={ROUTES.CHAT} element={<ChatPage />} />
                  <Route path="*" element={<NotFoundPage />} />
                </Route>
              </Route>
            </Routes>
          </ChatProvider>
        </UploadProvider>
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;
