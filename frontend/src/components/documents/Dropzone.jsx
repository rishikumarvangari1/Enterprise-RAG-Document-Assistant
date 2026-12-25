import { useRef, useState } from "react";
import { CloudUpload } from "lucide-react";
import { UPLOAD_RULES } from "../../utils/constants";
import "./documents.css";

// Drag-and-drop box. onFiles(filesArray) is called with the chosen files.
// compact: one-row version used on the dashboard.
function Dropzone({ onFiles, disabled = false, compact = false }) {
  const inputRef = useRef(null); // lets us "click" the hidden file input
  const [dragging, setDragging] = useState(false);

  const openPicker = () => {
    if (!disabled) inputRef.current.click();
  };

  const handleDrop = (event) => {
    event.preventDefault(); // stops the browser from opening the file
    setDragging(false);
    if (disabled) return;
    const files = Array.from(event.dataTransfer.files);
    if (files.length > 0) onFiles(files);
  };

  const handleChange = (event) => {
    const files = Array.from(event.target.files);
    if (files.length > 0) onFiles(files);
    event.target.value = ""; // lets the user pick the same file again later
  };

  const classes = [
    "dropzone",
    compact ? "dropzone--compact" : "",
    dragging ? "dropzone--active" : "",
    disabled ? "dropzone--disabled" : "",
  ]
    .join(" ")
    .trim();

  const hint = `PDF or TXT, up to ${UPLOAD_RULES.MAX_SIZE_MB} MB each`;

  return (
    <div
      className={classes}
      role="button"
      tabIndex={disabled ? -1 : 0}
      aria-disabled={disabled}
      aria-label="Choose files to upload"
      onClick={openPicker}
      onKeyDown={(event) => {
        if (event.key === "Enter" || event.key === " ") {
          event.preventDefault();
          openPicker();
        }
      }}
      onDragOver={(event) => {
        event.preventDefault(); // required, or the drop event never fires
        if (!disabled) setDragging(true);
      }}
      onDragLeave={() => setDragging(false)}
      onDrop={handleDrop}
    >
      <input
        ref={inputRef}
        type="file"
        multiple
        accept={UPLOAD_RULES.ALLOWED_EXTENSIONS.join(",")}
        onChange={handleChange}
        tabIndex={-1}
        hidden
      />
      <div className="dropzone__icon">
        <CloudUpload size={compact ? 22 : 28} aria-hidden="true" />
      </div>
      <div className="dropzone__text">
        <p className="dropzone__title">
          {compact ? "Drop files here to index them" : "Drag and drop files here"}
        </p>
        <p className="dropzone__hint">
          {compact ? hint : `or click to browse. ${hint}.`}
        </p>
      </div>
      {/* Looks like a button, but the whole box is the real control. */}
      {compact && <span className="btn btn--dark btn--sm">Choose files</span>}
    </div>
  );
}

export default Dropzone;
