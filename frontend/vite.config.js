import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

// In development, requests to /api/... are forwarded to the Spring Boot
// server, so the browser never makes a cross-origin request (no CORS setup).
const apiProxy = {
  "/api": {
    target: "http://localhost:8082",
    changeOrigin: true,
  },
};

export default defineConfig({
  plugins: [react()],
  server: { proxy: apiProxy },
  preview: { proxy: apiProxy },
});
