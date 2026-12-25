import { createContext } from "react";

// Holds { status, checkedAt, recheck }.
// status is "checking", "online" or "offline".
export const HealthContext = createContext(null);
