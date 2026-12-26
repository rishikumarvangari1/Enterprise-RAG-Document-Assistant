import axios from "axios";
import { API_BASE_URL } from "../utils/constants";
import { AUTH_EXPIRED_EVENT, clearAuthSession, getStoredToken } from "./authSession";

// One shared Axios instance. Every API file imports this.
const axiosClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 60000, // 60s default. Slow calls set their own timeout.
});

// Attach stored JWT Bearer token for protected backend routes (/api/rag/**, /api/documents/**).
axiosClient.interceptors.request.use((config) => {
  const token = getStoredToken();
  if (token) {
    config.headers = config.headers ?? {};
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// Turn any failure into a plain Error with a readable message.
// The backend's GlobalExceptionHandler replies to errors with
// { success: false, message: "..." }.
axiosClient.interceptors.response.use(
  (response) => response,
  (error) => {
    let message;

    const backendMessage = error.response?.data?.message;
    const status = error.response?.status;

    if (status === 401) {
      clearAuthSession();
      window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT));
      message = backendMessage || "Your session has expired. Please sign in again.";
    } else if (error.code === "ECONNABORTED") {
      message = "The request took too long. Please try again.";
    } else if (backendMessage) {
      message = backendMessage; // the backend explained what went wrong
    } else if (!error.response || [500, 502, 503, 504].includes(status)) {
      // No answer at all, or a server error with no explanation. This is also
      // what the Vite dev proxy returns when Spring Boot is not running.
      message = "Cannot reach the server. Check that the backend is running.";
    } else {
      message = `Request failed (status ${status}).`;
    }

    return Promise.reject(new Error(message));
  }
);

export default axiosClient;
