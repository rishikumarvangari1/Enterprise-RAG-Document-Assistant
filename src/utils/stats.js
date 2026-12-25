import { getFileType } from "./formatters";

// Totals shown on the dashboard, calculated from the document list.
export const computeDocumentStats = (documents) => {
  const totalChunks = documents.reduce((sum, d) => sum + (d.totalChunks || 0), 0);
  const totalSize = documents.reduce((sum, d) => sum + (d.size || 0), 0);

  const byType = {};
  documents.forEach((d) => {
    const type = getFileType(d.name);
    byType[type] = (byType[type] || 0) + 1;
  });

  return {
    count: documents.length,
    totalChunks,
    totalSize,
    avgChunks: documents.length ? Math.round(totalChunks / documents.length) : 0,
    byType,
  };
};

const dayKey = (date) =>
  `${date.getFullYear()}-${date.getMonth()}-${date.getDate()}`;

// Number of uploads per day for the last `days` days, oldest first.
export const uploadsPerDay = (documents, days = 7) => {
  const result = [];
  for (let i = days - 1; i >= 0; i -= 1) {
    const date = new Date();
    date.setHours(12, 0, 0, 0);
    date.setDate(date.getDate() - i);
    result.push({
      key: dayKey(date),
      label: date.toLocaleDateString("en-GB", { weekday: "short" }),
      count: 0,
    });
  }
  documents.forEach((doc) => {
    const entry = result.find((r) => r.key === dayKey(new Date(doc.uploadedAt)));
    if (entry) entry.count += 1;
  });
  return result;
};
