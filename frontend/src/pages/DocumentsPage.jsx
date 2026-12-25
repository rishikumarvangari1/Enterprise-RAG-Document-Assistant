import { useCallback, useMemo, useState } from "react";
import { FileSearch, Files } from "lucide-react";
import PageHeader from "../components/layout/PageHeader";
import Panel from "../components/common/Panel";
import Button from "../components/common/Button";
import ButtonLink from "../components/common/ButtonLink";
import Skeleton from "../components/common/Skeleton";
import ErrorMessage from "../components/common/ErrorMessage";
import EmptyState from "../components/common/EmptyState";
import SegmentedControl from "../components/common/SegmentedControl";
import SearchField from "../components/common/SearchField";
import SelectField from "../components/common/SelectField";
import DocumentTable from "../components/documents/DocumentTable";
import DocumentDetails from "../components/documents/DocumentDetails";
import useDocuments from "../hooks/useDocuments";
import useAuth from "../hooks/useAuth";
import { getFileType } from "../utils/formatters";
import { ROUTES } from "../utils/constants";
import "../components/documents/documents.css";

const SORT_OPTIONS = [
  { value: "newest", label: "Newest first" },
  { value: "oldest", label: "Oldest first" },
  { value: "name", label: "Name (A to Z)" },
  { value: "size", label: "Largest size" },
  { value: "chunks", label: "Most chunks" },
];

// How each sort option orders two documents.
const SORTERS = {
  newest: (a, b) => new Date(b.uploadedAt) - new Date(a.uploadedAt),
  oldest: (a, b) => new Date(a.uploadedAt) - new Date(b.uploadedAt),
  name: (a, b) => a.name.localeCompare(b.name),
  size: (a, b) => b.size - a.size,
  chunks: (a, b) => b.totalChunks - a.totalChunks,
};

function DocumentsPage() {
  const { documents, loading, error, reload } = useDocuments();
  const { isDemo } = useAuth();
  const [search, setSearch] = useState("");
  const [typeFilter, setTypeFilter] = useState("all");
  const [sort, setSort] = useState("newest");
  const [selectedId, setSelectedId] = useState(null);

  // Counts shown on the filter buttons.
  const counts = useMemo(() => {
    const result = { all: documents.length, PDF: 0, TXT: 0 };
    documents.forEach((doc) => {
      const type = getFileType(doc.name);
      if (type in result) result[type] += 1;
    });
    return result;
  }, [documents]);

  // Apply search, type filter and sorting.
  const visible = useMemo(() => {
    const query = search.trim().toLowerCase();
    return documents
      .filter((doc) => typeFilter === "all" || getFileType(doc.name) === typeFilter)
      .filter((doc) => doc.name.toLowerCase().includes(query))
      .sort(SORTERS[sort]);
  }, [documents, search, typeFilter, sort]);

  const selected = documents.find((doc) => doc.id === selectedId) ?? null;
  const closeDetails = useCallback(() => setSelectedId(null), []);

  const clearFilters = () => {
    setSearch("");
    setTypeFilter("all");
  };

  let content;
  if (loading) {
    content = <Skeleton rows={5} />;
  } else if (error) {
    content = (
      <div style={{ padding: "8px 24px 24px" }}>
        <ErrorMessage message={error} onRetry={reload} />
      </div>
    );
  } else if (documents.length === 0) {
    content = (
      <EmptyState
        icon={Files}
        title="No documents yet"
        description="Upload a PDF or text file and it will appear here once it is indexed."
        action={<ButtonLink to={ROUTES.UPLOAD}>Upload documents</ButtonLink>}
      />
    );
  } else if (visible.length === 0) {
    content = (
      <EmptyState
        icon={FileSearch}
        title="No matching documents"
        description="Try a different search or clear the filters."
        action={
          <Button variant="secondary" onClick={clearFilters}>
            Clear filters
          </Button>
        }
      />
    );
  } else {
    content = (
      <DocumentTable documents={visible} selectedId={selectedId} onSelect={setSelectedId} />
    );
  }

  return (
    <>
      <PageHeader
        title="Documents"
        subtitle="Browse the documents that are indexed and available to the assistant."
        actions={<ButtonLink to={ROUTES.UPLOAD}>Upload documents</ButtonLink>}
      />
      <p className="note">
        {isDemo
          ? "Local demo files and extracted text are saved in this browser."
          : "This list shows files uploaded from this browser. The backend does not provide a document list yet."}
      </p>

      <div className="toolbar">
        <div className="toolbar__search">
          <SearchField
            label="Search documents"
            placeholder="Search by file name"
            value={search}
            onChange={setSearch}
          />
        </div>
        <SegmentedControl
          label="Filter by file type"
          value={typeFilter}
          onChange={setTypeFilter}
          options={[
            { value: "all", label: "All", count: counts.all },
            { value: "PDF", label: "PDF", count: counts.PDF },
            { value: "TXT", label: "TXT", count: counts.TXT },
          ]}
        />
        <div className="toolbar__spacer" />
        <SelectField label="Sort by" value={sort} onChange={setSort} options={SORT_OPTIONS} />
      </div>

      {!loading && !error && documents.length > 0 && (
        <div className="results-head" aria-live="polite">
          Documents ({visible.length})
        </div>
      )}

      <Panel flush>{content}</Panel>

      {selected && <DocumentDetails document={selected} onClose={closeDetails} />}
    </>
  );
}

export default DocumentsPage;
