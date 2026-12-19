import { useEffect, useState, type FormEvent, type MouseEvent } from "react";
import { ApiNetworkError } from "../../../services/HttpClient";
import {
  createTask,
  updateTask,
  type CreateProjectTaskPayload,
  type ProjectAssignee,
  type ProjectTask,
  type ProjectTaskStatus,
  type UpdateProjectTaskPayload,
} from "./projectTasksApi";
import { TASK_STATUS_OPTIONS } from "./TaskStatusDropdown";
import styles from "./TaskModal.module.css";

export interface TaskModalProps {
  readonly projectId: string;
  readonly assignees: readonly ProjectAssignee[];
  readonly initialTask: ProjectTask | null;
  readonly onClose: () => void;
  readonly onSaved: (savedTask: ProjectTask, mode: "create" | "edit") => void;
}

function pad2(n: number): string {
  return String(n).padStart(2, "0");
}

function getTodayLocalDateString(): string {
  const now = new Date();
  return `${now.getFullYear()}-${pad2(now.getMonth() + 1)}-${pad2(now.getDate())}`;
}

function parseDueDateToLocalFields(isoDate: string | null): {
  date: string;
  time: string;
} {
  if (!isoDate) {
    return { date: "", time: "" };
  }
  const parsed = new Date(isoDate);
  if (Number.isNaN(parsed.getTime())) {
    return { date: "", time: "" };
  }
  const date = `${parsed.getFullYear()}-${pad2(parsed.getMonth() + 1)}-${pad2(parsed.getDate())}`;
  const hours = parsed.getHours();
  const minutes = parsed.getMinutes();
  const time =
    hours === 23 && minutes === 59 ? "" : `${pad2(hours)}:${pad2(minutes)}`;
  return { date, time };
}

function buildDueDateIso(dateStr: string, timeStr: string): string | null {
  if (!dateStr) {
    return null;
  }
  const [year, month, day] = dateStr.split("-").map(Number);
  if (!year || !month || !day) {
    return null;
  }
  let hours = 23;
  let minutes = 59;
  if (timeStr) {
    const [h, m] = timeStr.split(":").map(Number);
    if (!Number.isNaN(h) && !Number.isNaN(m)) {
      hours = h;
      minutes = m;
    }
  }
  const localDate = new Date(year, month - 1, day, hours, minutes, 0, 0);
  if (Number.isNaN(localDate.getTime())) {
    return null;
  }
  return localDate.toISOString();
}

function extractApiErrorMessage(err: unknown, fallback: string): string {
  if (err instanceof ApiNetworkError && err.responseBody) {
    const body = err.responseBody as { message?: unknown; detail?: unknown };
    if (typeof body.message === "string" && body.message.trim()) {
      return body.message;
    }
    if (typeof body.detail === "string" && body.detail.trim()) {
      return body.detail;
    }
  }
  return fallback;
}

export function TaskModal({
  projectId,
  assignees,
  initialTask,
  onClose,
  onSaved,
}: TaskModalProps) {
  const isEdit = initialTask !== null;
  const initialDue = parseDueDateToLocalFields(initialTask?.dueDate ?? null);

  const [title, setTitle] = useState(initialTask?.title ?? "");
  const [description, setDescription] = useState(
    initialTask?.description ?? "",
  );
  const [assigneeId, setAssigneeId] = useState(initialTask?.assigneeId ?? "");
  const [status, setStatus] = useState<ProjectTaskStatus>(
    initialTask?.status ?? "TODO",
  );
  const [dueDate, setDueDate] = useState(initialDue.date);
  const [dueTime, setDueTime] = useState(initialDue.time);

  const [titleError, setTitleError] = useState<string | null>(null);
  const [dueDateError, setDueDateError] = useState<string | null>(null);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const todayLocalDate = getTodayLocalDateString();

  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape" && !isSubmitting) {
        onClose();
      }
    };
    document.addEventListener("keydown", handleKeyDown);
    return () => document.removeEventListener("keydown", handleKeyDown);
  }, [isSubmitting, onClose]);

  const handleBackdropClick = (event: MouseEvent<HTMLDivElement>) => {
    if (event.target === event.currentTarget && !isSubmitting) {
      onClose();
    }
  };

  const handleClearDueDate = () => {
    setDueDate("");
    setDueTime("");
    if (dueDateError) setDueDateError(null);
  };

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const trimmedTitle = title.trim();
    if (!trimmedTitle) {
      setTitleError("Task title is required.");
      return;
    }
    if (trimmedTitle.length > 255) {
      setTitleError("Task title must be 255 characters or fewer.");
      return;
    }

    const computedDueIso = buildDueDateIso(dueDate, dueTime);
    const dueDateChanged =
      !isEdit || dueDate !== initialDue.date || dueTime !== initialDue.time;

    if (
      computedDueIso &&
      dueDateChanged &&
      new Date(computedDueIso).getTime() < Date.now()
    ) {
      setDueDateError("Due date must be in the future.");
      return;
    }

    setTitleError(null);
    setDueDateError(null);
    setSubmitError(null);
    setIsSubmitting(true);

    const trimmedDesc = description.trim();

    try {
      if (isEdit && initialTask) {
        const hadAssignee = initialTask.assigneeId !== null;
        const hadDueDate = initialTask.dueDate !== null;

        const payload: UpdateProjectTaskPayload = {
          title: trimmedTitle,
          description: trimmedDesc,
          status,
          ...(assigneeId
            ? { assigneeId }
            : hadAssignee
              ? { clearAssignee: true }
              : {}),
          ...(!dueDateChanged
            ? {}
            : computedDueIso
              ? { dueDate: computedDueIso }
              : hadDueDate
                ? { clearDueDate: true }
                : {}),
        };

        const updated = await updateTask(projectId, initialTask.id, payload);
        onSaved(updated, "edit");
      } else {
        const payload: CreateProjectTaskPayload = {
          title: trimmedTitle,
          ...(trimmedDesc ? { description: trimmedDesc } : {}),
          status,
          ...(assigneeId ? { assigneeId } : {}),
          ...(computedDueIso ? { dueDate: computedDueIso } : {}),
        };

        const created = await createTask(projectId, payload);
        onSaved(created, "create");
      }
    } catch (err: unknown) {
      setSubmitError(
        extractApiErrorMessage(
          err,
          isEdit
            ? "Could not save task changes. Please try again."
            : "Could not create task. Please try again.",
        ),
      );
      setIsSubmitting(false);
    }
  };

  return (
    <div
      className={styles.backdrop}
      role="presentation"
      onClick={handleBackdropClick}
    >
      <div
        className={styles.dialog}
        role="dialog"
        aria-modal="true"
        aria-labelledby="task-modal-title"
      >
        <header className={styles.header}>
          <h2 id="task-modal-title" className={styles.title}>
            {isEdit ? "Edit task" : "New task"}
          </h2>
          <button
            type="button"
            className={styles.closeBtn}
            aria-label="Close modal"
            disabled={isSubmitting}
            onClick={onClose}
          >
            ×
          </button>
        </header>

        <form className={styles.form} onSubmit={(e) => void handleSubmit(e)}>
          <div className={styles.body}>
            {submitError && (
              <div className={styles.errorAlert} role="alert">
                {submitError}
              </div>
            )}

            <div className={styles.fieldGroup}>
              <label htmlFor="task-title-input" className={styles.label}>
                Task title <span className={styles.requiredMark}>*</span>
              </label>
              <input
                id="task-title-input"
                type="text"
                className={styles.input}
                maxLength={255}
                value={title}
                disabled={isSubmitting}
                autoFocus
                onChange={(e) => {
                  setTitle(e.target.value);
                  if (titleError) setTitleError(null);
                }}
              />
              {titleError && (
                <p className={styles.fieldError} role="alert">
                  {titleError}
                </p>
              )}
            </div>

            <div className={styles.fieldGroup}>
              <label htmlFor="task-description-input" className={styles.label}>
                Description
              </label>
              <textarea
                id="task-description-input"
                className={styles.textarea}
                rows={3}
                value={description}
                disabled={isSubmitting}
                onChange={(e) => setDescription(e.target.value)}
              />
            </div>

            <div className={styles.fieldGroup}>
              <label htmlFor="task-assignee-select" className={styles.label}>
                Assign to
              </label>
              <select
                id="task-assignee-select"
                className={styles.select}
                value={assigneeId}
                disabled={isSubmitting}
                onChange={(e) => setAssigneeId(e.target.value)}
              >
                <option value="">Unassigned</option>
                {assignees.map((member) => (
                  <option key={member.userId} value={member.userId}>
                    @{member.username}
                  </option>
                ))}
              </select>
            </div>

            <div className={styles.fieldGroup}>
              <label htmlFor="task-status-select" className={styles.label}>
                Status
              </label>
              <select
                id="task-status-select"
                className={styles.select}
                value={status}
                disabled={isSubmitting}
                onChange={(e) => setStatus(e.target.value as ProjectTaskStatus)}
              >
                {TASK_STATUS_OPTIONS.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </select>
            </div>

            <div className={styles.fieldGroup}>
              <div className={styles.labelRow}>
                <label htmlFor="task-due-date-input" className={styles.label}>
                  Due date
                </label>
                {dueDate && (
                  <button
                    type="button"
                    className={styles.clearLink}
                    disabled={isSubmitting}
                    onClick={handleClearDueDate}
                  >
                    Clear
                  </button>
                )}
              </div>

              <div className={styles.dateTimeRow}>
                <input
                  id="task-due-date-input"
                  type="date"
                  className={styles.input}
                  min={todayLocalDate}
                  value={dueDate}
                  disabled={isSubmitting}
                  onChange={(e) => {
                    const nextDate = e.target.value;
                    setDueDate(nextDate);
                    if (!nextDate) {
                      setDueTime("");
                    }
                    if (dueDateError) setDueDateError(null);
                  }}
                />

                <div className={styles.timeCol}>
                  <input
                    id="task-due-time-input"
                    type="time"
                    className={styles.input}
                    aria-label="Due time (optional)"
                    placeholder="End of day"
                    value={dueTime}
                    disabled={isSubmitting || !dueDate}
                    onChange={(e) => {
                      setDueTime(e.target.value);
                      if (dueDateError) setDueDateError(null);
                    }}
                  />
                  <span className={styles.hint}>
                    {dueDate && !dueTime
                      ? "Defaults to End of day (11:59 PM)"
                      : "Optional time (End of day)"}
                  </span>
                </div>
              </div>
              {dueDateError && (
                <p className={styles.fieldError} role="alert">
                  {dueDateError}
                </p>
              )}
            </div>
          </div>

          <footer className={styles.footer}>
            <button
              type="button"
              className={styles.cancelBtn}
              disabled={isSubmitting}
              onClick={onClose}
            >
              Cancel
            </button>
            <button
              type="submit"
              className={styles.primaryBtn}
              disabled={isSubmitting}
            >
              {isSubmitting ? "Saving..." : "Save task"}
            </button>
          </footer>
        </form>
      </div>
    </div>
  );
}
