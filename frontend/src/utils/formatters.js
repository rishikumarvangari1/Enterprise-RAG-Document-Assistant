// 2457600 -> "2.3 MB"
export const formatFileSize = (bytes) => {
  if (!bytes) return "0 B";
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
};

// "2026-12-02T09:05:00Z" -> "2 Dec 2026"
export const formatDate = (value) =>
  new Date(value).toLocaleDateString("en-GB", {
    day: "numeric",
    month: "short",
    year: "numeric",
  });

// "2026-12-02T09:05:00Z" -> "2 Dec 2026, 09:05"
export const formatDateTime = (value) =>
  new Date(value).toLocaleString("en-GB", {
    day: "numeric",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });

// A timestamp (ms or ISO string) -> "Just now", "5 min ago", "Yesterday"...
export const formatRelative = (value) => {
  const time = new Date(value).getTime();
  const minutes = Math.floor((Date.now() - time) / 60000);
  if (minutes < 1) return "Just now";
  if (minutes < 60) return `${minutes} min ago`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours} h ago`;
  const days = Math.floor(hours / 24);
  if (days === 1) return "Yesterday";
  if (days < 7) return `${days} days ago`;
  return formatDate(time);
};

// Shortens long text: truncate("Hello world", 5) -> "Hello..."
export const truncate = (text, max) =>
  text.length <= max ? text : `${text.slice(0, max).trimEnd()}...`;

// "report.PDF" -> "PDF"
export const getFileType = (name) => {
  const dot = name.lastIndexOf(".");
  return dot >= 0 ? name.slice(dot + 1).toUpperCase() : "FILE";
};
