import { ChevronDown } from "lucide-react";
import "./common.css";

// options: [{ value, label }]
function SelectField({ label, value, onChange, options }) {
  return (
    <label className="field-pill">
      <span className="field-pill__label">{label}</span>
      <select value={value} onChange={(event) => onChange(event.target.value)}>
        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
      <ChevronDown size={16} aria-hidden="true" />
    </label>
  );
}

export default SelectField;
