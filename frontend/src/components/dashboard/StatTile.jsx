import "./dashboard.css";

// A single number with a label. icon is a component (for example FileText).
function StatTile({ icon: Icon, label, value, hint }) {
  return (
    <div className="stat-tile">
      <div className="stat-tile__top">
        <span>{label}</span>
        <span className="stat-tile__icon">
          <Icon size={17} aria-hidden="true" />
        </span>
      </div>
      <div className="stat-tile__value">{value}</div>
      {hint && <div className="stat-tile__hint">{hint}</div>}
    </div>
  );
}

export default StatTile;
