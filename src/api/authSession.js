import { clearDemoSession, loadDemoSession } from "./demoAuth";

const TOKEN_KEY = "rag_access_token";
const USER_KEY = "rag_user";
const EXPIRY_KEY = "rag_token_expires_at";

export const AUTH_EXPIRED_EVENT = "rag:auth-expired";

export const getStoredToken = () => localStorage.getItem(TOKEN_KEY);

export const getStoredUser = () => {
  const rawUser = localStorage.getItem(USER_KEY);
  if (!rawUser) return null;

  try {
    return JSON.parse(rawUser);
  } catch {
    clearAuthSession();
    return null;
  }
};

export const loadAuthSession = () => {
  const token = getStoredToken();
  const user = getStoredUser();
  const expiresAt = Number(localStorage.getItem(EXPIRY_KEY));

  if (token && user && (!expiresAt || expiresAt > Date.now())) {
    return { token, user, isDemo: false };
  }

  clearAuthSession();
  const demoUser = loadDemoSession();
  return demoUser ? { token: null, user: demoUser, isDemo: true } : null;
};

export const saveAuthSession = (authResponse) => {
  if (!authResponse?.accessToken || !authResponse.user) {
    throw new Error("The server returned an invalid sign-in response.");
  }

  clearDemoSession();
  localStorage.setItem(TOKEN_KEY, authResponse.accessToken);
  localStorage.setItem(USER_KEY, JSON.stringify(authResponse.user));

  const expiresIn = Number(authResponse.expiresIn);
  if (Number.isFinite(expiresIn) && expiresIn > 0) {
    localStorage.setItem(EXPIRY_KEY, String(Date.now() + expiresIn * 1000));
  } else {
    localStorage.removeItem(EXPIRY_KEY);
  }

  return { token: authResponse.accessToken, user: authResponse.user };
};

export const clearAuthSession = () => {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
  localStorage.removeItem(EXPIRY_KEY);
};
