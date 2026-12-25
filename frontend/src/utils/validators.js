import { UPLOAD_RULES } from "./constants";

// Returns an error message if the file cannot be uploaded, or null if it is fine.
export const validateFile = (file) => {
  const name = file.name.toLowerCase();

  const hasAllowedType = UPLOAD_RULES.ALLOWED_EXTENSIONS.some((ext) =>
    name.endsWith(ext)
  );
  if (!hasAllowedType) {
    return "Only PDF and TXT files are supported.";
  }
  if (file.size === 0) {
    return "This file is empty.";
  }
  if (file.size > UPLOAD_RULES.MAX_SIZE_MB * 1024 * 1024) {
    return `File is larger than ${UPLOAD_RULES.MAX_SIZE_MB} MB.`;
  }
  return null;
};
