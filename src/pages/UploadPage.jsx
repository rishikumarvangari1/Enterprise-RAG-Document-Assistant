import { Files, MessageSquareText } from "lucide-react";
import PageHeader from "../components/layout/PageHeader";
import Panel from "../components/common/Panel";
import Button from "../components/common/Button";
import ButtonLink from "../components/common/ButtonLink";
import Dropzone from "../components/documents/Dropzone";
import UploadQueue from "../components/documents/UploadQueue";
import useUploads from "../hooks/useUploads";
import { ROUTES, UPLOAD_RULES } from "../utils/constants";
import "../components/documents/documents.css";

// What the backend does with an uploaded file (from DocumentProcessingService
// and VectorStoreService).
const STEPS = [
  { title: "Extract text", text: "PDF pages and text files are read." },
  { title: "Split into chunks", text: "The text is cut into small passages." },
  { title: "Create embeddings", text: "Each passage becomes a vector." },
  { title: "Store for search", text: "Vectors are saved in the vector database." },
];

function UploadPage() {
  const { items, busy, readyCount, finishedCount, addFiles, startAll, retry, remove, clearFinished } =
    useUploads();

  const doneCount = items.filter((i) => i.status === "done").length;
  const allFinished = items.length > 0 && items.every((i) => ["done", "failed", "rejected"].includes(i.status));

  return (
    <>
      <PageHeader
        title="Upload documents"
        subtitle="Add PDF or text files. They are processed and indexed so the AI assistant can answer questions from them."
      />

      <div className="two-col">
        <div className="stack">
          <Panel>
            <Dropzone onFiles={(files) => addFiles(files)} />

            {items.length > 0 && (
              <>
                <div style={{ height: 24 }} />
                <UploadQueue items={items} onRetry={retry} onRemove={remove} />

                <div className="upload-toolbar">
                  <div className="upload-toolbar__group">
                    <Button onClick={startAll} disabled={readyCount === 0}>
                      {readyCount > 1 ? `Upload ${readyCount} files` : "Upload file"}
                    </Button>
                    <Button variant="ghost" onClick={clearFinished} disabled={finishedCount === 0}>
                      Clear finished
                    </Button>
                  </div>
                  {busy && <span className="note">Processing may take a while for large PDFs.</span>}
                </div>
              </>
            )}
          </Panel>

          {allFinished && doneCount > 0 && (
            <Panel
              title={`${doneCount} ${doneCount === 1 ? "document is" : "documents are"} ready`}
              subtitle="You can ask questions about them now."
              action={
                <div className="upload-toolbar__group">
                  <ButtonLink to={ROUTES.DOCUMENTS} variant="secondary" size="sm">
                    <Files size={15} aria-hidden="true" />
                    View documents
                  </ButtonLink>
                  <ButtonLink to={ROUTES.CHAT} size="sm">
                    <MessageSquareText size={15} aria-hidden="true" />
                    Ask a question
                  </ButtonLink>
                </div>
              }
            >
              <p className="note">
                Indexed documents stay available to the assistant even after you close this page.
              </p>
            </Panel>
          )}
        </div>

        <Panel tone="dark" title="How indexing works" subtitle="Every file goes through four steps.">
          <ol className="steps">
            {STEPS.map((step) => (
              <li className="steps__item" key={step.title}>
                <div className="steps__title">{step.title}</div>
                <div className="steps__text">{step.text}</div>
              </li>
            ))}
          </ol>
          <ul className="rule-list">
            <li>
              <span>Accepted types</span>
              <span>PDF, TXT</span>
            </li>
            <li>
              <span>Maximum size</span>
              <span>{UPLOAD_RULES.MAX_SIZE_MB} MB per file</span>
            </li>
            <li>
              <span>Several files</span>
              <span>Uploaded one by one</span>
            </li>
          </ul>
        </Panel>
      </div>
    </>
  );
}

export default UploadPage;
