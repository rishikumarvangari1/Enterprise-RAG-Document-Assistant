import { useEffect, useState } from "react";
import { loginUser, registerUser } from "../api/authService";
import AuthContext from "./authContext";
import {
  AUTH_EXPIRED_EVENT,
  clearAuthSession,
  loadAuthSession,
  saveAuthSession,
} from "../api/authSession";
import {
  clearDemoSession,
  registerDemoUser,
  signInDemoUser,
} from "../api/demoAuth";

function AuthProvider({ children }) {
  const [session, setSession] = useState(loadAuthSession);

  useEffect(() => {
    const handleExpiredSession = () => setSession(null);
    window.addEventListener(AUTH_EXPIRED_EVENT, handleExpiredSession);
    return () => window.removeEventListener(AUTH_EXPIRED_EVENT, handleExpiredSession);
  }, []);

  const signIn = async (email, password) => {
    const authResponse = await loginUser(email, password);
    setSession(saveAuthSession(authResponse));
  };

  const register = async (email, password) => {
    const authResponse = await registerUser(email, password);
    setSession(saveAuthSession(authResponse));
  };

  const signInDemo = async (email, password) => {
    const user = await signInDemoUser(email, password);
    setSession({ token: null, user, isDemo: true });
  };

  const registerDemo = async (email, password) => {
    const user = await registerDemoUser(email, password);
    setSession({ token: null, user, isDemo: true });
  };

  const signOut = () => {
    clearAuthSession();
    clearDemoSession();
    setSession(null);
  };

  return (
    <AuthContext.Provider
      value={{
        user: session?.user ?? null,
        isDemo: session?.isDemo ?? false,
        signIn,
        register,
        signInDemo,
        registerDemo,
        signOut,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export default AuthProvider;
