import { readJSON, storageKey, writeJSON } from "../utils/storage";
import { uid } from "../utils/ids";

// A small log of what the user did in this browser (uploads, questions).
// It feeds the "Activity" list on the dashboard.
const KEY = storageKey("activity");
const MAX_EVENTS = 50;

// Newest first. Each event: { id, type, at, ...details }
export const getActivity = () => readJSON(KEY, []);

// type: "upload_success" | "upload_failed" | "question"
export const logActivity = (type, details = {}) => {
  const event = { id: uid(), type, at: Date.now(), ...details };
  writeJSON(KEY, [event, ...getActivity()].slice(0, MAX_EVENTS));
};
