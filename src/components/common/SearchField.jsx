import { Search, X } from "lucide-react";
import "./common.css";

function SearchField({ value, onChange, placeholder, label }) {
  return (
    <label className="field-pill">
      <Search size={18} aria-hidden="true" />
      <span className="sr-only">{label}</span>
      <input
        type="text"
        value={value}
        placeholder={placeholder}
        onChange={(event) => onChange(event.target.value)}
      />
      {value && (
        <button
          type="button"
          className="field-pill__clear"
          aria-label="Clear search"
          onClick={() => onChange("")}
        >
          <X size={16} />
        </button>
      )}
    </label>
  );
}

export default SearchField;
