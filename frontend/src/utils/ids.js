// A unique id. crypto.randomUUID only exists on https and localhost,
// so we fall back to a random string elsewhere (for example a LAN address).
export const uid = () =>
  typeof crypto !== "undefined" && typeof crypto.randomUUID === "function"
    ? crypto.randomUUID()
    : `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`;
