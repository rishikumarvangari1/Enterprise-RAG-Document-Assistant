import axiosClient from "./axiosClient";
import { ENDPOINTS } from "../utils/constants";

// Returns true if the backend answered, false if it did not.
// We only check that the server replies, because the app does not depend
// on the exact shape of the monitoring response.
export const checkBackend = async () => {
  try {
    await axiosClient.get(ENDPOINTS.HEALTH, { timeout: 10000 });
    return true;
  } catch {
    return false;
  }
};
