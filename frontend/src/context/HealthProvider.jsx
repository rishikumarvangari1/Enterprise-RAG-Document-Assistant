import { useCallback, useEffect, useMemo, useState } from "react";
import { HealthContext } from "./healthContext";
import { checkBackend } from "../api/healthApi";
import { HEALTH_POLL_MS } from "../utils/constants";

// Checks the backend once on start, then every 30 seconds.
function HealthProvider({ children }) {
  const [state, setState] = useState({ status: "checking", checkedAt: null });
  const [tick, setTick] = useState(0); // change it to trigger a new check

  useEffect(() => {
    let cancelled = false;
    checkBackend().then((ok) => {
      if (!cancelled) {
        setState({ status: ok ? "online" : "offline", checkedAt: new Date() });
      }
    });
    return () => {
      cancelled = true;
    };
  }, [tick]);

  useEffect(() => {
    const timer = setInterval(() => setTick((t) => t + 1), HEALTH_POLL_MS);
    return () => clearInterval(timer);
  }, []);

  // Manual re-check (shows "checking" until the answer arrives).
  const recheck = useCallback(() => {
    setState((current) => ({ ...current, status: "checking" }));
    setTick((t) => t + 1);
  }, []);

  const value = useMemo(() => ({ ...state, recheck }), [state, recheck]);

  return <HealthContext.Provider value={value}>{children}</HealthContext.Provider>;
}

export default HealthProvider;
