import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { BrainCircuit } from "lucide-react";
import Button from "../components/common/Button";
import ErrorMessage from "../components/common/ErrorMessage";
import {
  loginUser,
  registerUser,
  saveAuthSession,
  extractErrorMessage,
} from "../services/api";
import { ROUTES } from "../utils/constants";

function LoginPage() {
  const navigate = useNavigate();
  const [mode, setMode] = useState("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    setLoading(true);
    try {
      const response =
        mode === "login"
          ? await loginUser(email, password)
          : await registerUser(email, password);
      saveAuthSession(response);
      navigate(ROUTES.DASHBOARD, { replace: true });
    } catch (err) {
      setError(extractErrorMessage(err, "Authentication failed."));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div
      style={{
        minHeight: "100vh",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        padding: "24px",
        background: "var(--color-bg, #f4f6fb)",
      }}
    >
      <div
        style={{
          width: "100%",
          maxWidth: "420px",
          background: "#ffffff",
          borderRadius: "12px",
          padding: "32px",
          boxShadow: "0 8px 30px rgba(15, 23, 42, 0.08)",
          display: "grid",
          gap: "20px",
        }}
      >
        <div style={{ display: "flex", alignItems: "center", gap: "12px" }}>
          <BrainCircuit size={28} />
          <div>
            <h1 style={{ fontSize: "1.25rem", margin: 0 }}>
              Enterprise RAG Assistant
            </h1>
            <p style={{ margin: 0, fontSize: "0.875rem", opacity: 0.7 }}>
              {mode === "login"
                ? "Sign in to access your vector workspace"
                : "Create a new account (min 12-char password)"}
            </p>
          </div>
        </div>

        {error && <ErrorMessage message={error} />}

        <form onSubmit={handleSubmit} style={{ display: "grid", gap: "14px" }}>
          <label style={{ display: "grid", gap: "6px", fontSize: "0.9rem" }}>
            Email
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@company.com"
              style={{
                padding: "10px 12px",
                borderRadius: "8px",
                border: "1px solid #cbd5e1",
              }}
            />
          </label>

          <label style={{ display: "grid", gap: "6px", fontSize: "0.9rem" }}>
            Password
            <input
              type="password"
              required
              minLength={mode === "register" ? 12 : 1}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder={mode === "register" ? "At least 12 characters" : "••••••••••••"}
              style={{
                padding: "10px 12px",
                borderRadius: "8px",
                border: "1px solid #cbd5e1",
              }}
            />
          </label>

          <Button type="submit" loading={loading}>
            {mode === "login" ? "Sign in" : "Create account"}
          </Button>
        </form>

        <div style={{ textAlign: "center", fontSize: "0.875rem" }}>
          <button
            type="button"
            onClick={() => {
              setMode(mode === "login" ? "register" : "login");
              setError("");
            }}
            style={{
              background: "none",
              border: "none",
              color: "#2563eb",
              cursor: "pointer",
              textDecoration: "underline",
            }}
          >
            {mode === "login"
              ? "Need an account? Register"
              : "Already have an account? Sign in"}
          </button>
        </div>
      </div>
    </div>
  );
}

export default LoginPage;
