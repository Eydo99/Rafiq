import { useEffect, useRef, useState } from "react";
import type { FormEvent } from "react";
import type { SupportedLocale } from "../../../config/env.config";
import type { ClassCardDto } from "../../../models/interfaces/classes.dto";
import { ApiNetworkError } from "../../../services/HttpClient";
import { dateKey } from "../../dashboard/dashboardFormat";
import { projectsApi } from "../services/projectsApi";
import type { ProjectSummary } from "../types/project.types";
import styles from "../pages/ProjectsPage.module.css";

interface Props {
  courses: readonly Pick<ClassCardDto, "id" | "code" | "name">[];
  coursesUnavailable: boolean;
  selectedCourseId: string;
  fixedCourse?: boolean;
  locale?: SupportedLocale;
  onClose: () => void;
  onCreated: (project: ProjectSummary) => void;
}

export function NewProjectModal({
  courses,
  coursesUnavailable,
  selectedCourseId,
  fixedCourse = false,
  locale = "en",
  onClose,
  onCreated,
}: Props) {
  const dialog = useRef<HTMLDialogElement>(null);
  const submitting = useRef(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const t = (en: string, ar: string) => (locale === "ar" ? ar : en);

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
      setError(t("Enter a project title.", "أدخل عنوان المشروع."));
      return;
    }

    const date = String(fields.get("dueDate") ?? "");
    if (date && date < dateKey(new Date())) {
      setError(
        t(
          "Choose today or a later date for the deadline.",
          "اختر اليوم أو موعدًا لاحقًا.",
        ),
      );
      return;
    }
    submitting.current = true;
    setSaving(true);
    setError("");

    try {
      const project = await projectsApi.create({
        title,
        description: String(fields.get("description") ?? "").trim() || null,
        courseId: fixedCourse
          ? selectedCourseId
          : String(fields.get("courseId") ?? "") || null,
        dueDate: date ? new Date(`${date}T23:59:59`).toISOString() : null,
      });
      onCreated(project);
    } catch (error) {
      setError(
        error instanceof ApiNetworkError && error.statusCode === 404
          ? fixedCourse
            ? t(
                "This course is no longer available.",
                "هذا المقرر لم يعد متاحًا.",
              )
            : t(
                "That course is no longer available. Choose another course or create a personal project.",
                "هذا المقرر لم يعد متاحًا. اختر مقررًا آخر أو أنشئ مشروعًا شخصيًا.",
              )
          : t(
              "Couldn't create the project. Please try again.",
              "تعذّر إنشاء المشروع. حاول مرة أخرى.",
            ),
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
        <h2 id="new-project-title">{t("New project", "مشروع جديد")}</h2>
        <button
          type="button"
          className={styles.iconButton}
          disabled={saving}
          aria-label={t("Close", "إغلاق")}
          onClick={() => dialog.current?.close()}
        >
          ×
        </button>
      </header>
      <form className={styles.form} onSubmit={submit} aria-busy={saving}>
        <label>
          {t("Title", "العنوان")}
          <input
            name="title"
            className={styles.field}
            required
            maxLength={255}
          />
        </label>
        <label>
          {t("Description", "الوصف")}
          <textarea name="description" className={styles.field} rows={3} />
        </label>
        <label>
          {t("Course", "المقرر")}
          <select
            name="courseId"
            className={styles.field}
            defaultValue={selectedCourseId}
            disabled={fixedCourse}
          >
            {!fixedCourse && (
              <option value="">{t("Personal project", "مشروع شخصي")}</option>
            )}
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
            {t(
              "Courses couldn’t be loaded. You can still create a personal project.",
              "تعذّر تحميل المقررات. لا يزال بإمكانك إنشاء مشروع شخصي.",
            )}
          </p>
        )}
        <label>
          {t("Target deadline", "الموعد النهائي")}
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
            {t("Cancel", "إلغاء")}
          </button>
          <button
            type="submit"
            className={styles.primaryButton}
            disabled={saving}
          >
            {saving
              ? t("Creating…", "جارٍ الإنشاء…")
              : t("Create project", "إنشاء المشروع")}
          </button>
        </footer>
      </form>
    </dialog>
  );
}
