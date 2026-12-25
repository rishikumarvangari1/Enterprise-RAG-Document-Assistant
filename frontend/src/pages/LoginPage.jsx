import { useState } from "react";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import Button from "../components/common/Button";
import ErrorMessage from "../components/common/ErrorMessage";
import useAuth from "../hooks/useAuth";
import { ROUTES } from "../utils/constants";
import "./auth.css";

function LoginPage() {
  const { user, signIn, register, signInDemo, registerDemo } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const [mode, setMode] = useState("login");
  const [demoMode, setDemoMode] = useState(import.meta.env.DEV);
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  if (user) return <Navigate to={ROUTES.DASHBOARD} replace />;

  const isRegister = mode === "register";

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError("");

    if (isRegister && password !== confirmPassword) {
      setError("Passwords do not match.");
      return;
    }

    if (isRegister && new TextEncoder().encode(password).length > 72) {
      setError("Password must be no more than 72 UTF-8 bytes.");
      return;
    }

    setSubmitting(true);
    try {
      if (demoMode) {
        if (isRegister) {
          await registerDemo(email.trim(), password);
        } else {
          await signInDemo(email.trim(), password);
        }
      } else if (isRegister) {
        await register(email.trim(), password);
      } else {
        await signIn(email.trim(), password);
      }

      const returnTo = location.state?.from?.pathname;
      navigate(returnTo && returnTo !== ROUTES.LOGIN ? returnTo : ROUTES.DASHBOARD, {
        replace: true,
      });
    } catch (requestError) {
      setError(requestError.message || "Unable to sign in. Please try again.");
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="auth-page">
      <section className="auth-card" aria-labelledby="auth-title">
        <div className="auth-card__brand">RAG Assistant</div>
        <h1 id="auth-title">{isRegister ? "Create your account" : "Welcome back"}</h1>
        <p className="auth-card__intro">
          {demoMode
            ? "Sign in or create a local account to get started."
            : isRegister
            ? "Create an account to upload documents and ask questions."
            : "Sign in to access your documents and assistant."}
        </p>

        <ErrorMessage message={error} />

        <form className="auth-form" onSubmit={handleSubmit}>
          <label htmlFor="auth-email">Email</label>
          <input
            id="auth-email"
            type="email"
            autoComplete="email"
            maxLength={320}
            required
            value={email}
            onChange={(event) => setEmail(event.target.value)}
          />

          <label htmlFor="auth-password">Password</label>
          <input
            id="auth-password"
            type="password"
            autoComplete={isRegister ? "new-password" : "current-password"}
            minLength={demoMode || isRegister ? 12 : undefined}
            maxLength={72}
            required
            value={password}
            onChange={(event) => setPassword(event.target.value)}
          />
          {(demoMode || isRegister) && (
            <p className="auth-form__hint">Use at least 12 characters.</p>
          )}

          {isRegister && (
            <>
              <label htmlFor="auth-confirm-password">Confirm password</label>
              <input
                id="auth-confirm-password"
                type="password"
                autoComplete="new-password"
                minLength={12}
                maxLength={72}
                required
                value={confirmPassword}
                onChange={(event) => setConfirmPassword(event.target.value)}
              />
            </>
          )}

          <Button type="submit" loading={submitting} className="auth-form__submit">
            {isRegister ? "Create account" : "Sign in"}
          </Button>
        </form>

        <p className="auth-card__switch">
          {isRegister ? "Already have an account?" : "New to RAG Assistant?"}{" "}
          <button
            type="button"
            onClick={() => {
              setError("");
              setMode(isRegister ? "login" : "register");
            }}
          >
            {isRegister ? "Sign in" : "Create account"}
          </button>
        </p>

        {import.meta.env.DEV && !demoMode && (
          <p className="auth-card__switch">
            Backend unavailable?{" "}
            <button
              type="button"
              onClick={() => {
                setError("");
                setDemoMode(true);
              }}
            >
              Try local demo
            </button>
          </p>
        )}

        {import.meta.env.DEV && demoMode && (
          <p className="auth-card__switch">
            Have a backend account?{" "}
            <button
              type="button"
              onClick={() => {
                setError("");
                setMode("login");
                setConfirmPassword("");
                setDemoMode(false);
              }}
            >
              Use backend sign in
            </button>
          </p>
        )}
      </section>
    </main>
  );
}

export default LoginPage;
