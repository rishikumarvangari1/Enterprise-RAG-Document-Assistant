import { BrowserRouter, Routes, Route } from "react-router-dom";
import MainLayout from "./components/layout/MainLayout";
import HealthProvider from "./context/HealthProvider";
import UploadProvider from "./context/UploadProvider";
import ChatProvider from "./context/ChatProvider";
import DashboardPage from "./pages/DashboardPage";
import UploadPage from "./pages/UploadPage";
import DocumentsPage from "./pages/DocumentsPage";
import ChatPage from "./pages/ChatPage";
import NotFoundPage from "./pages/NotFoundPage";
import { ROUTES } from "./utils/constants";

function App() {
  return (
    <BrowserRouter>
      {/* These providers sit above the pages, so background work (uploads,
          answers being written) continues while the user changes page. */}
      <HealthProvider>
        <UploadProvider>
          <ChatProvider>
            <Routes>
              {/* Every route inside here is wrapped by MainLayout */}
              <Route element={<MainLayout />}>
                <Route path={ROUTES.DASHBOARD} element={<DashboardPage />} />
                <Route path={ROUTES.UPLOAD} element={<UploadPage />} />
                <Route path={ROUTES.DOCUMENTS} element={<DocumentsPage />} />
                <Route path={ROUTES.CHAT} element={<ChatPage />} />
                <Route path="*" element={<NotFoundPage />} />
              </Route>
            </Routes>
          </ChatProvider>
        </UploadProvider>
      </HealthProvider>
    </BrowserRouter>
  );
}

export default App;
