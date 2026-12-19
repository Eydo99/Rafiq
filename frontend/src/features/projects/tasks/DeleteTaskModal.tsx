import { useEffect, useState, type MouseEvent } from "react";
import { ApiNetworkError } from "../../../services/HttpClient";
import { deleteTask, type ProjectTask } from "./projectTasksApi";
import styles from "./TaskModal.module.css";

export interface DeleteTaskModalProps {
  readonly projectId: string;
  readonly task: ProjectTask;
  readonly onClose: () => void;
  readonly onDeleted: (taskId: string) => void;
}

function extractDeleteError(err: unknown): string {
  if (err instanceof ApiNetworkError && err.responseBody) {
    const body = err.responseBody as { message?: unknown; detail?: unknown };
    if (typeof body.message === "string" && body.message.trim()) {
      return body.message;
    }
    if (typeof body.detail === "string" && body.detail.trim()) {
      return body.detail;
    }
  }
  return "Could not delete this task. Please try again.";
}

export function DeleteTaskModal({
  projectId,
  task,
  onClose,
  onDeleted,
}: DeleteTaskModalProps) {
  const [isDeleting, setIsDeleting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape" && !isDeleting) {
        onClose();
      }
    };
    document.addEventListener("keydown", handleKeyDown);
    return () => document.removeEventListener("keydown", handleKeyDown);
  }, [isDeleting, onClose]);

  const handleBackdropClick = (event: MouseEvent<HTMLDivElement>) => {
    if (event.target === event.currentTarget && !isDeleting) {
      onClose();
    }
  };

  const handleConfirmDelete = async () => {
    setError(null);
    setIsDeleting(true);
    try {
      await deleteTask(projectId, task.id);
      onDeleted(task.id);
    } catch (err: unknown) {
      setError(extractDeleteError(err));
      setIsDeleting(false);
    }
  };

  return (
    <div
      className={styles.backdrop}
      role="presentation"
      onClick={handleBackdropClick}
    >
      <div
        className={`${styles.dialog} ${styles.dialogCompact}`}
        role="alertdialog"
        aria-modal="true"
        aria-labelledby="delete-task-modal-title"
        aria-describedby="delete-task-modal-desc"
      >
        <header className={styles.header}>
          <h2 id="delete-task-modal-title" className={styles.title}>
            Delete task
          </h2>
          <button
            type="button"
            className={styles.closeBtn}
            aria-label="Close modal"
            disabled={isDeleting}
            onClick={onClose}
          >
            ×
          </button>
        </header>

        <div className={styles.body}>
          {error && (
            <div className={styles.errorAlert} role="alert">
              {error}
            </div>
          )}

          <p id="delete-task-modal-desc" className={styles.confirmMessage}>
            Are you sure you want to delete{" "}
            <span className={styles.confirmTaskTitle}>
              &ldquo;{task.title}&rdquo;
            </span>
            ? This action cannot be undone.
          </p>
        </div>

        <footer className={styles.footer}>
          <button
            type="button"
            className={styles.cancelBtn}
            disabled={isDeleting}
            onClick={onClose}
          >
            Cancel
          </button>
          <button
            type="button"
            className={styles.dangerBtn}
            disabled={isDeleting}
            onClick={() => void handleConfirmDelete()}
          >
            {isDeleting ? "Deleting..." : "Delete task"}
          </button>
        </footer>
      </div>
    </div>
  );
}
