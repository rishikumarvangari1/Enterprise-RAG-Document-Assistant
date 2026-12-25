import "./common.css";

// A white (or dark) rounded container with an optional title row.
// tone: "light" | "dark"
// flush: removes the body padding (used for tables)
function Panel({
  title,
  subtitle,
  action,
  tone = "light",
  flush = false,
  className = "",
  children,
}) {
  return (
    <section className={`panel panel--${tone} ${className}`.trim()}>
      {(title || action) && (
        <header className="panel__head">
          <div>
            <h2 className="panel__title">{title}</h2>
            {subtitle && <p className="panel__subtitle">{subtitle}</p>}
          </div>
          {action}
        </header>
      )}
      <div className={flush ? "panel__body panel__body--flush" : "panel__body"}>
        {children}
      </div>
    </section>
  );
}

export default Panel;
