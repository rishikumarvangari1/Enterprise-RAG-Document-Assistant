import { useMemo } from "react";
import { Files, FileX, HelpCircle, Layers, TriangleAlert, Upload } from "lucide-react";
import PageHeader from "../components/layout/PageHeader";
import Panel from "../components/common/Panel";
import ErrorMessage from "../components/common/ErrorMessage";
import EmptyState from "../components/common/EmptyState";
import Skeleton from "../components/common/Skeleton";
import ButtonLink from "../components/common/ButtonLink";
import { Link } from "react-router-dom";
import StatTile from "../components/dashboard/StatTile";
import QuickUpload from "../components/dashboard/QuickUpload";
import RecentDocuments from "../components/dashboard/RecentDocuments";
import ProcessingStats from "../components/dashboard/ProcessingStats";
import ActivityFeed from "../components/dashboard/ActivityFeed";
import useDocuments from "../hooks/useDocuments";
import useActivity from "../hooks/useActivity";
import useAuth from "../hooks/useAuth";
import { computeDocumentStats, uploadsPerDay } from "../utils/stats";
import { formatFileSize } from "../utils/formatters";
import { ROUTES } from "../utils/constants";
import "../components/dashboard/dashboard.css";

function DashboardPage() {
  const { documents, loading, error, reload } = useDocuments();
  const activity = useActivity();
  const { isDemo } = useAuth();

  const stats = useMemo(() => computeDocumentStats(documents), [documents]);
  const perDay = useMemo(() => uploadsPerDay(documents), [documents]);

  const questionsAsked = activity.filter((e) => e.type === "question").length;
  const failedUploads = activity.filter((e) => e.type === "upload_failed").length;
  const show = (value) => (loading || error ? "-" : value);

  return (
    <>
      <PageHeader
        title="Dashboard"
        subtitle="An overview of your indexed documents, processing and assistant activity."
        actions={
          <ButtonLink to={ROUTES.CHAT} variant="dark">
            Ask the assistant
          </ButtonLink>
        }
      />
      <ErrorMessage message={error} onRetry={reload} />

      <div className="dash">
        <div className="dash__main">
          <QuickUpload />

          <div className="stat-row">
            <StatTile icon={Files} label="Documents" value={show(stats.count)} hint="Indexed and searchable" />
            <StatTile icon={Layers} label="Text chunks" value={show(stats.totalChunks)} hint={loading || error ? "From indexed files" : `${formatFileSize(stats.totalSize)} of source files`} />
            <StatTile icon={HelpCircle} label="Questions" value={questionsAsked} hint="From this browser" />
            <StatTile icon={TriangleAlert} label="Upload errors" value={failedUploads} hint="From this browser" />
          </div>

          <Panel
            title="Recent documents"
            flush
            action={
              <Link to={ROUTES.DOCUMENTS} className="link-action">
                View all
              </Link>
            }
          >
            {loading ? (
              <Skeleton rows={3} />
            ) : documents.length === 0 ? (
              <EmptyState
                icon={FileX}
                title="No documents yet"
                description="Drop a file in the box above to index your first document."
              />
            ) : (
              <RecentDocuments documents={documents.slice(0, 5)} />
            )}
          </Panel>

          <Panel title="Processing statistics" subtitle="Calculated from the documents listed above">
            {loading ? (
              <Skeleton rows={3} />
            ) : documents.length === 0 ? (
              <EmptyState
                icon={Upload}
                title="Nothing to analyse yet"
                description="Statistics appear after your first upload."
              />
            ) : (
              <ProcessingStats stats={stats} perDay={perDay} />
            )}
          </Panel>

          <p className="note">
            {isDemo
              ? "Local demo documents are extracted and saved in this browser."
              : "Document figures include only files uploaded from this browser, because the backend does not provide a document list yet."}
          </p>
        </div>

        <aside className="dash__side">
          <Panel title="Activity" subtitle="Your recent actions in this browser">
            {activity.length === 0 ? (
              <p className="note">
                No activity yet. Uploads and questions will be listed here.
              </p>
            ) : (
              <ActivityFeed events={activity.slice(0, 6)} />
            )}
          </Panel>
        </aside>
      </div>
    </>
  );
}

export default DashboardPage;
