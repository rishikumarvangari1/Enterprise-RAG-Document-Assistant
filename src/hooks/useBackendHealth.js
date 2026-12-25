import { useContext } from "react";
import { HealthContext } from "../context/healthContext";

// Returns { status, checkedAt, recheck }.
function useBackendHealth() {
  return useContext(HealthContext);
}

export default useBackendHealth;
