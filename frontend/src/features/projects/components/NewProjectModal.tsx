import { useEffect, useRef, useState } from "react";
import type { FormEvent } from "react";
import type { ClassCardDto } from "../../../models/interfaces/classes.dto";
import { ApiNetworkError } from "../../../services/HttpClient";
import { dateKey } from "../../dashboard/dashboardFormat";
import { projectsApi } from "../services/projectsApi";
import type { ProjectSummary } from "../types/project.types";
import styles from "../pages/ProjectsPage.module.css";

interface Props {
  courses: readonly ClassCardDto[];
  coursesUnavailable: boolean;
  selectedCourseId: string;
  onClose: () => void;
  onCreated: (project: ProjectSummary) => void;
}

export function NewProjectModal({
  courses,
  coursesUnavailable,
  selectedCourseId,
  onClose,
  onCreated,
}: Props) {
  const dialog = useRef<HTMLDialogElement>(null);
  const submitting = useRef(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    const element = dialog.current;
    if (element && !element.open) element.showModal();
  }, []);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting.current) return;
    const fields = new FormData(event.currentTarget);
    const title = String(fields.get("title") ?? "").trim();
    if (!title) {
      setError("Enter a project title.");
      return;
    }

    const date = String(fields.get("dueDate") ?? "");
    if (date && date < dateKey(new Date())) {
      setError("Choose today or a later date for the deadline.");
      return;
    }
    submitting.current = true;
    setSaving(true);
    setError("");

    try {
      const project = await projectsApi.create({
        title,
        description: String(fields.get("description") ?? "").trim() || null,
        courseId: String(fields.get("courseId") ?? "") || null,
        dueDate: date ? new Date(`${date}T23:59:59`).toISOString() : null,
      });
      onCreated(project);
    } catch (error) {
      setError(
        error instanceof ApiNetworkError && error.statusCode === 404
          ? "That course is no longer available. Choose another course or create a personal project."
          : "Couldn't create the project. Please try again.",
      );
    } finally {
      submitting.current = false;
      setSaving(false);
    }
  }

  return (
    <dialog
      ref={dialog}
      className={styles.dialog}
      aria-labelledby="new-project-title"
      onClose={onClose}
      onCancel={(event) => {
        if (submitting.current) event.preventDefault();
      }}
    >
      <header className={styles.dialogHeader}>
        <h2 id="new-project-title">New project</h2>
        <button
          type="button"
          className={styles.iconButton}
          disabled={saving}
          aria-label="Close"
          onClick={() => dialog.current?.close()}
        >
          ×
        </button>
      </header>
      <form className={styles.form} onSubmit={submit} aria-busy={saving}>
        <label>
          Title
          <input
            name="title"
            className={styles.field}
            required
            maxLength={255}
          />
        </label>
        <label>
          Description
          <textarea name="description" className={styles.field} rows={3} />
        </label>
        <label>
          Course
          <select
            name="courseId"
            className={styles.field}
            defaultValue={selectedCourseId}
          >
            <option value="">Personal project</option>
            {courses.map((course) => (
              <option key={course.id} value={course.id}>
                {course.code ? `${course.code} · ` : ""}
                {course.name}
              </option>
            ))}
          </select>
        </label>
        {coursesUnavailable && (
          <p className={styles.muted}>
            Courses couldn’t be loaded. You can still create a personal project.
          </p>
        )}
        <label>
          Target deadline
          <input
            type="date"
            name="dueDate"
            className={styles.field}
            min={dateKey(new Date())}
          />
        </label>
        {error && (
          <p role="alert" className={styles.error}>
            {error}
          </p>
        )}
        <footer className={styles.dialogActions}>
          <button
            type="button"
            className={styles.secondaryButton}
            disabled={saving}
            onClick={() => dialog.current?.close()}
          >
            Cancel
          </button>
          <button
            type="submit"
            className={styles.primaryButton}
            disabled={saving}
          >
            {saving ? "Creating…" : "Create project"}
          </button>
        </footer>
      </form>
    </dialog>
  );
}
