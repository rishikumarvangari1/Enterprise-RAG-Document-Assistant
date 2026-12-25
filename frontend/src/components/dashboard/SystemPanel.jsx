import { RefreshCw } from "lucide-react";
import Panel from "../common/Panel";
import Button from "../common/Button";
import useBackendHealth from "../../hooks/useBackendHealth";
import { formatRelative } from "../../utils/formatters";
import { API_BASE_URL, ENDPOINTS } from "../../utils/constants";
import "./dashboard.css";

const STATUS_TEXT = {
  checking: "Checking...",
  online: "Connected",
  offline: "Unreachable",
};

// Dark panel: backend connection status and the endpoints the app uses.
function SystemPanel() {
  const { status, checkedAt, recheck } = useBackendHealth();

  return (
    <Panel tone="dark" title="System status" subtitle="Connection to the Spring Boot backend">
      <dl className="system">
        <div className="system__row">
          <dt>Backend</dt>
          <dd>
            <span className={`status-dot status-dot--${status}`} aria-hidden="true" />
            {STATUS_TEXT[status]}
          </dd>
        </div>
        <div className="system__row">
          <dt>Server address</dt>
          <dd>{API_BASE_URL || "This site (proxied)"}</dd>
        </div>
        <div className="system__row">
          <dt>Last checked</dt>
          <dd>{checkedAt ? formatRelative(checkedAt) : "-"}</dd>
        </div>
      </dl>

      <div className="system__endpoints">
        <div><span>POST</span>{ENDPOINTS.UPLOAD}</div>
        <div><span>POST</span>{ENDPOINTS.ASK}</div>
        <div><span>GET</span>{ENDPOINTS.HEALTH}</div>
      </div>

      <Button variant="on-dark" size="sm" onClick={recheck} disabled={status === "checking"}>
        <RefreshCw size={14} className={status === "checking" ? "spin" : ""} aria-hidden="true" />
        Check connection
      </Button>
    </Panel>
  );
}

export default SystemPanel;
