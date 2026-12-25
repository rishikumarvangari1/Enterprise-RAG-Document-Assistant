import "./common.css";

// options: [{ value, label, count? }]
function SegmentedControl({ options, value, onChange, label }) {
  return (
    <div className="segmented" role="radiogroup" aria-label={label}>
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          role="radio"
          aria-checked={value === option.value}
          className="segmented__item"
          onClick={() => onChange(option.value)}
        >
          {option.label}
          {option.count !== undefined && (
            <span className="segmented__count">{option.count}</span>
          )}
        </button>
      ))}
    </div>
  );
}

export default SegmentedControl;
