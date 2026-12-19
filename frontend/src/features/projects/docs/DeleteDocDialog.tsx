import { useEffect, useRef } from "react";
import styles from "./ProjectDocsTab.module.css";

interface DeleteDocDialogProps {
  readonly title: string;
  readonly busy: boolean;
  readonly error?: string;
  readonly onCancel: () => void;
  readonly onConfirm: () => void;
}

export function DeleteDocDialog({
  title,
  busy,
  error,
  onCancel,
  onConfirm,
}: DeleteDocDialogProps) {
  const cancelRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    cancelRef.current?.focus();
  }, []);

  useEffect(() => {
    const handleKey = (event: KeyboardEvent) => {
      if (event.key === "Escape" && !busy) onCancel();
    };
    window.addEventListener("keydown", handleKey);
    return () => window.removeEventListener("keydown", handleKey);
  }, [busy, onCancel]);

  return (
    <div className={styles.backdrop}>
      <section
        className={styles.modal}
        role="dialog"
        aria-modal="true"
        aria-labelledby="delete-doc-title"
        aria-describedby="delete-doc-description"
      >
        <h2 id="delete-doc-title" className={styles.heading}>
          Delete document?
        </h2>
        <p id="delete-doc-description" className={styles.muted}>
          Delete “{title}” from this project? This cannot be undone.
        </p>
        {error && (
          <p className={styles.error} role="alert">
            {error}
          </p>
        )}
        <div className={styles.actions}>
          <button
            ref={cancelRef}
            type="button"
            className={styles.secondary}
            disabled={busy}
            onClick={onCancel}
          >
            Cancel
          </button>
          <button
            type="button"
            className={styles.danger}
            disabled={busy}
            onClick={onConfirm}
          >
            {busy ? "Deleting…" : "Delete"}
          </button>
        </div>
      </section>
    </div>
  );
}
