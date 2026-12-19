import { useEffect, useId, useState } from "react";
import type { FormEvent } from "react";
import type { ProjectDocTag } from "../types/project.types";
import { projectDocsApi } from "./projectDocsApi";
import { isHttpUrl } from "./projectDocLinks";
import styles from "./ProjectDocsTab.module.css";

export const DOC_TAGS: ReadonlyArray<{ value: ProjectDocTag; label: string }> =
  [
    { value: "GUIDELINE", label: "Guideline" },
    { value: "REPORT", label: "Report" },
    { value: "SLIDES", label: "Slides" },
    { value: "DESIGN", label: "Design" },
    { value: "OTHER", label: "Other" },
  ];

const maxFileSize = 10 * 1024 * 1024;

interface AddDocModalProps {
  readonly projectId: string;
  readonly onClose: () => void;
  readonly onUploaded: () => void;
}

export function AddDocModal({
  projectId,
  onClose,
  onUploaded,
}: AddDocModalProps) {
  const [mode, setMode] = useState<"upload" | "link">("upload");
  const [url, setUrl] = useState("");
  const [file, setFile] = useState<File | null>(null);
  const [title, setTitle] = useState("");
  const [titleEdited, setTitleEdited] = useState(false);
  const [tag, setTag] = useState<ProjectDocTag>("OTHER");
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [dragging, setDragging] = useState(false);
  const fileInputId = useId();

  useEffect(() => {
    const handleKey = (event: KeyboardEvent) => {
      if (event.key === "Escape" && !submitting) onClose();
    };
    window.addEventListener("keydown", handleKey);
    return () => window.removeEventListener("keydown", handleKey);
  }, [onClose, submitting]);

  const selectFile = (selected: File | undefined) => {
    if (!selected) return;
    if (!/\.(pdf|docx|png|jpe?g)$/i.test(selected.name)) {
      setFile(null);
      setError("Choose a PDF, DOCX, PNG or JPG file.");
      return;
    }
    if (selected.size === 0 || selected.size > maxFileSize) {
      setFile(null);
      setError("Choose a nonempty file up to 10 MB.");
      return;
    }
    setError("");
    setFile(selected);
    if (!titleEdited) setTitle(selected.name.replace(/\.[^.]+$/, ""));
  };

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (mode === "upload" && !file) {
      setError("Choose a file to upload.");
      return;
    }
    if (mode === "link" && (!title.trim() || !isHttpUrl(url.trim()))) {
      setError("Enter a title and a valid HTTP or HTTPS URL.");
      return;
    }
    setSubmitting(true);
    setError("");
    try {
      if (mode === "link") {
        await projectDocsApi.attachLink(
          projectId,
          title.trim(),
          url.trim(),
          tag,
        );
      } else if (file) {
        await projectDocsApi.upload(projectId, file, title.trim(), tag);
      }
      onUploaded();
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : "Could not add the document.",
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className={styles.backdrop}>
      <section
        className={styles.modal}
        role="dialog"
        aria-modal="true"
        aria-labelledby="add-doc-title"
      >
        <h2 id="add-doc-title" className={styles.heading}>
          Add document
        </h2>
        <div className={styles.filters} aria-label="Document type">
          {(["upload", "link"] as const).map((option) => (
            <button
              key={option}
              type="button"
              className={styles.chip}
              aria-pressed={mode === option}
              disabled={submitting}
              onClick={() => {
                setMode(option);
                setError("");
              }}
            >
              {option === "upload" ? "Upload file" : "Attach link"}
            </button>
          ))}
        </div>
        <form className={styles.form} onSubmit={(event) => void submit(event)}>
          <label className={styles.field}>
            Title
            <input
              value={title}
              maxLength={255}
              onChange={(event) => {
                setTitleEdited(true);
                setTitle(event.target.value);
              }}
              placeholder="Document title"
            />
          </label>
          <label className={styles.field}>
            Tag
            <select
              value={tag}
              onChange={(event) => setTag(event.target.value as ProjectDocTag)}
            >
              {DOC_TAGS.map((option) => (
                <option key={option.value} value={option.value}>
                  {option.label}
                </option>
              ))}
            </select>
          </label>
          {mode === "link" ? (
            <label className={styles.field}>
              URL
              <input
                type="url"
                value={url}
                onChange={(event) => setUrl(event.target.value)}
                placeholder="https://example.com"
                required
              />
            </label>
          ) : (
            <div
              className={`${styles.dropzone} ${dragging ? styles.dropzoneActive : ""}`}
              onDragOver={(event) => {
                event.preventDefault();
                setDragging(true);
              }}
              onDragLeave={(event) => {
                if (
                  !event.currentTarget.contains(
                    event.relatedTarget as Node | null,
                  )
                ) {
                  setDragging(false);
                }
              }}
              onDrop={(event) => {
                event.preventDefault();
                setDragging(false);
                selectFile(event.dataTransfer.files[0]);
              }}
            >
              <span className={styles.uploadIcon} aria-hidden="true">
                <svg
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="1.8"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                >
                  <path d="M12 16V4m-5 5 5-5 5 5" />
                  <path d="M4 16v3a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-3" />
                </svg>
              </span>
              <strong>Drop a file here</strong>
              <span className={styles.fileHint}>
                PDF, DOCX, PNG or JPG · up to 10 MB
              </span>
              <input
                id={fileInputId}
                className={styles.fileInput}
                type="file"
                accept=".pdf,.docx,.png,.jpg,.jpeg"
                onChange={(event) => {
                  selectFile(event.target.files?.[0]);
                  event.target.value = "";
                }}
              />
              <label className={styles.chooseFile} htmlFor={fileInputId}>
                Choose file
              </label>
              {file && (
                <span className={styles.selectedFile} aria-live="polite">
                  {file.name}
                </span>
              )}
            </div>
          )}
          {error && (
            <p className={styles.error} role="alert">
              {error}
            </p>
          )}
          <div className={styles.actions}>
            <button
              type="button"
              className={styles.secondary}
              onClick={onClose}
              disabled={submitting}
            >
              Cancel
            </button>
            <button
              type="submit"
              className={styles.primary}
              disabled={submitting || (mode === "upload" && !file)}
            >
              {submitting
                ? mode === "link"
                  ? "Attaching…"
                  : "Uploading…"
                : mode === "link"
                  ? "Attach link"
                  : "Upload"}
            </button>
          </div>
        </form>
      </section>
    </div>
  );
}
