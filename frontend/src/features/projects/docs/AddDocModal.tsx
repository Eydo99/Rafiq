import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import type { ProjectDocTag } from "../types/project.types";
import { projectDocsApi } from "./projectDocsApi";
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
  const [file, setFile] = useState<File | null>(null);
  const [title, setTitle] = useState("");
  const [titleEdited, setTitleEdited] = useState(false);
  const [tag, setTag] = useState<ProjectDocTag>("OTHER");
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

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
    if (!file) {
      setError("Choose a file to upload.");
      return;
    }
    setSubmitting(true);
    setError("");
    try {
      await projectDocsApi.upload(projectId, file, title.trim(), tag);
      onUploaded();
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : "Could not upload the document.",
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
          <label
            className={styles.dropzone}
            onDragOver={(event) => event.preventDefault()}
            onDrop={(event) => {
              event.preventDefault();
              selectFile(event.dataTransfer.files[0]);
            }}
          >
            <strong>
              {file ? file.name : "Drop a file here or choose a file"}
            </strong>
            <span>PDF, DOCX, PNG or JPG, up to 10 MB</span>
            <input
              type="file"
              accept=".pdf,.docx,.png,.jpg,.jpeg"
              onChange={(event) => selectFile(event.target.files?.[0])}
            />
          </label>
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
              disabled={submitting || !file}
            >
              {submitting ? "Uploading…" : "Upload"}
            </button>
          </div>
        </form>
      </section>
    </div>
  );
}
