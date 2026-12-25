const USERS_KEY = "rag:demo-users";
const SESSION_KEY = "rag:demo-session";
const PASSWORD_ITERATIONS = 120000;

const normalizeEmail = (email) => email.trim().toLowerCase();

const readUsers = () => {
  const raw = localStorage.getItem(USERS_KEY);
  if (!raw) return [];

  const users = JSON.parse(raw);
  if (!Array.isArray(users)) {
    throw new Error("Local demo accounts are unreadable. Clear this site's storage and try again.");
  }
  return users;
};

const toHex = (bytes) =>
  Array.from(bytes, (byte) => byte.toString(16).padStart(2, "0")).join("");

const fromHex = (value) =>
  Uint8Array.from(value.match(/.{2}/g) ?? [], (byte) => Number.parseInt(byte, 16));

const derivePasswordHash = async (password, salt) => {
  if (!globalThis.crypto?.subtle) {
    throw new Error("Secure browser cryptography is unavailable. Open this app on localhost.");
  }

  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(password),
    "PBKDF2",
    false,
    ["deriveBits"]
  );
  const bits = await crypto.subtle.deriveBits(
    {
      name: "PBKDF2",
      salt,
      iterations: PASSWORD_ITERATIONS,
      hash: "SHA-256",
    },
    key,
    256
  );
  return toHex(new Uint8Array(bits));
};

const passwordsMatch = (left, right) => {
  if (left.length !== right.length) return false;
  let difference = 0;
  for (let index = 0; index < left.length; index += 1) {
    difference |= left.charCodeAt(index) ^ right.charCodeAt(index);
  }
  return difference === 0;
};

const saveDemoSession = (user) => {
  localStorage.setItem(SESSION_KEY, JSON.stringify(user));
  return user;
};

export const registerDemoUser = async (email, password) => {
  if (!import.meta.env.DEV) {
    throw new Error("Local demo accounts are only available during development.");
  }
  if (password.length < 12 || new TextEncoder().encode(password).length > 72) {
    throw new Error("Password must contain at least 12 characters and no more than 72 UTF-8 bytes.");
  }

  const normalizedEmail = normalizeEmail(email);
  const users = readUsers();
  if (users.some((user) => user.email === normalizedEmail)) {
    throw new Error("An account with this email already exists in local demo mode.");
  }

  const salt = crypto.getRandomValues(new Uint8Array(16));
  const record = {
    email: normalizedEmail,
    salt: toHex(salt),
    passwordHash: await derivePasswordHash(password, salt),
  };
  const user = {
    id: `local-demo:${normalizedEmail}`,
    email: normalizedEmail,
    role: "USER",
  };

  localStorage.setItem(USERS_KEY, JSON.stringify([...users, record]));
  return saveDemoSession(user);
};

export const signInDemoUser = async (email, password) => {
  if (!import.meta.env.DEV) {
    throw new Error("Local demo accounts are only available during development.");
  }

  const normalizedEmail = normalizeEmail(email);
  const record = readUsers().find((user) => user.email === normalizedEmail);
  if (!record) throw new Error("Incorrect email or password.");

  const candidateHash = await derivePasswordHash(password, fromHex(record.salt));
  if (!passwordsMatch(candidateHash, record.passwordHash)) {
    throw new Error("Incorrect email or password.");
  }

  return saveDemoSession({
    id: `local-demo:${normalizedEmail}`,
    email: normalizedEmail,
    role: "USER",
  });
};

export const continueWithDemoUser = async (email, password) => {
  const normalizedEmail = normalizeEmail(email);
  const existingUser = readUsers().some((user) => user.email === normalizedEmail);
  return existingUser
    ? signInDemoUser(normalizedEmail, password)
    : registerDemoUser(normalizedEmail, password);
};

export const loadDemoSession = () => {
  const raw = localStorage.getItem(SESSION_KEY);
  if (!raw) return null;

  try {
    const user = JSON.parse(raw);
    return user?.id?.startsWith("local-demo:")
      && typeof user.email === "string"
      ? user
      : null;
  } catch {
    return null;
  }
};

export const hasDemoSession = () => Boolean(localStorage.getItem(SESSION_KEY));

export const clearDemoSession = () => localStorage.removeItem(SESSION_KEY);
