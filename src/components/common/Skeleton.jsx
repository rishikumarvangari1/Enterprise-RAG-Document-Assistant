import "./common.css";

// Grey placeholder rows shown while a table loads.
function Skeleton({ rows = 5 }) {
  return (
    <div className="skeleton-rows" role="status" aria-label="Loading">
      {Array.from({ length: rows }, (_, index) => (
        <div className="skeleton-row" key={index}>
          <span className="skeleton" style={{ width: "70%" }} />
          <span className="skeleton" style={{ width: "50%" }} />
          <span className="skeleton" style={{ width: "40%" }} />
          <span className="skeleton" style={{ width: "60%" }} />
        </div>
      ))}
    </div>
  );
}

export default Skeleton;
