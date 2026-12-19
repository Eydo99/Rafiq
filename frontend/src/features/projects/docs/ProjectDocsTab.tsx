import { useEffect, useState } from "react";
import type { ProjectDocTag } from "../types/project.types";
import { useProjectEventRevision } from "../hooks/useProjectEvents";
import { AddDocModal, DOC_TAGS } from "./AddDocModal";
import { DeleteDocDialog } from "./DeleteDocDialog";
import { projectDocsApi } from "./projectDocsApi";
import type { ProjectDocSummary } from "./projectDocsApi";
import { isHttpUrl } from "./projectDocLinks";
import styles from "./ProjectDocsTab.module.css";

export interface ProjectDocsTabProps {
  readonly projectId: string;
}

function formatDate(value: string): string {
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? ""
    : new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(date);
}

export function ProjectDocsTab({ projectId }: ProjectDocsTabProps) {
  const [tag, setTag] = useState<ProjectDocTag | undefined>();
  const [docs, setDocs] = useState<ProjectDocSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [modalOpen, setModalOpen] = useState(false);
  const [revision, setRevision] = useState(0);
  const liveRevision = useProjectEventRevision("PROJECT_CHANGED", projectId);
  const [downloading, setDownloading] = useState<string | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<ProjectDocSummary | null>(
    null,
  );
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState("");

  useEffect(() => {
    let current = true;
    setLoading(true);
    setError("");
    projectDocsApi
      .list(projectId, tag)
      .then((items) => {
        if (current) setDocs(items);
      })
      .catch((err: unknown) => {
        if (current)
          setError(
            err instanceof Error ? err.message : "Could not load documents.",
          );
      })
      .finally(() => {
        if (current) setLoading(false);
      });
    return () => {
      current = false;
    };
  }, [projectId, tag, revision, liveRevision]);

  const download = async (doc: ProjectDocSummary) => {
    setDownloading(doc.id);
    setError("");
    try {
      await projectDocsApi.download(projectId, doc);
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : "Could not download the document.",
      );
    } finally {
      setDownloading(null);
    }
  };

  const confirmDelete = async () => {
    if (!deleteTarget || deleting) return;
    setDeleting(true);
    setDeleteError("");
    try {
      await projectDocsApi.delete(projectId, deleteTarget.id);
      setDeleteTarget(null);
      setRevision((n) => n + 1);
    } catch (err: unknown) {
      setDeleteError(
        err instanceof Error ? err.message : "Could not delete the document.",
      );
    } finally {
      setDeleting(false);
    }
  };

  return (
    <section aria-label="Project documents" className={styles.section}>
      <div className={styles.toolbar}>
        <h2 className={styles.heading}>Docs</h2>
        <button
          type="button"
          className={styles.primary}
          onClick={() => setModalOpen(true)}
        >
          + Add doc
        </button>
      </div>
      <div className={styles.filters} aria-label="Filter documents by tag">
        <button
          type="button"
          className={styles.chip}
          aria-pressed={!tag}
          onClick={() => setTag(undefined)}
        >
          All
        </button>
        {DOC_TAGS.map((option) => (
          <button
            key={option.value}
            type="button"
            className={styles.chip}
            aria-pressed={tag === option.value}
            onClick={() => setTag(option.value)}
          >
            {option.label}
          </button>
        ))}
      </div>
      {error && (
        <div className={styles.error} role="alert">
          {error}{" "}
          <button
            type="button"
            className={styles.secondary}
            onClick={() => setRevision((n) => n + 1)}
          >
            Refresh
          </button>
        </div>
      )}
      {loading ? (
        <p className={styles.muted}>Loading documents…</p>
      ) : docs.length === 0 ? (
        <p className={styles.muted}>No documents found.</p>
      ) : (
        <div className={styles.grid}>
          {docs.map((doc) => (
            <article key={doc.id} className={styles.card}>
              <div className={styles.pills}>
                <span className={styles.typePill}>{doc.docType}</span>
                <span className={styles.tagPill}>
                  {DOC_TAGS.find((option) => option.value === doc.tag)?.label ||
                    doc.tag}
                </span>
              </div>
              <h3 className={styles.cardTitle}>{doc.title}</h3>
              <p className={styles.muted}>
                {doc.uploadedByUsername ? `@${doc.uploadedByUsername} · ` : ""}
                {formatDate(doc.createdAt)}
              </p>
              <div className={styles.cardActions}>
                {doc.docType !== "LINK" && (
                  <button
                    type="button"
                    className={styles.secondary}
                    disabled={downloading === doc.id}
                    onClick={() => void download(doc)}
                  >
                    {downloading === doc.id ? "Downloading…" : "Download"}
                  </button>
                )}
                {doc.docType === "LINK" &&
                  doc.externalUrl &&
                  isHttpUrl(doc.externalUrl) && (
                    <a
                      className={styles.secondary}
                      href={doc.externalUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                    >
                      Open
                    </a>
                  )}
                {doc.canDelete && (
                  <button
                    type="button"
                    className={styles.deleteButton}
                    onClick={() => {
                      setDeleteError("");
                      setDeleteTarget(doc);
                    }}
                  >
                    Delete
                  </button>
                )}
              </div>
            </article>
          ))}
        </div>
      )}
      {modalOpen && (
        <AddDocModal
          projectId={projectId}
          onClose={() => setModalOpen(false)}
          onUploaded={() => {
            setModalOpen(false);
            setTag(undefined);
            setRevision((n) => n + 1);
          }}
        />
      )}
      {deleteTarget && (
        <DeleteDocDialog
          title={deleteTarget.title}
          busy={deleting}
          error={deleteError}
          onCancel={() => setDeleteTarget(null)}
          onConfirm={() => void confirmDelete()}
        />
      )}
    </section>
  );
}
