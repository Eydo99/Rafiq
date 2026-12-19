import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import type { ClassCardDto } from "../../../models/interfaces/classes.dto";
import { ClassesApiService } from "../../../services/ClassesApiService";
import { dateKey } from "../../dashboard/dashboardFormat";
import type {
  ProjectDetail,
  UpdateProjectRequest,
} from "../services/projectsApi";
import { ProjectWorkspaceDialog } from "./ProjectWorkspaceDialog";
import type { WorkspaceText } from "./ProjectWorkspaceDialog";
import styles from "../pages/ProjectWorkspacePage.module.css";

const classesApi = new ClassesApiService();

interface Props {
  project: ProjectDetail;
  busy: boolean;
  error: string;
  onSave: (request: UpdateProjectRequest) => void;
  onClose: () => void;
  t: WorkspaceText;
}

export function EditProjectModal({
  project,
  busy,
  error,
  onSave,
  onClose,
  t,
}: Props) {
  const [courses, setCourses] = useState<readonly ClassCardDto[]>([]);
  const [selectedCourse, setSelectedCourse] = useState(project.courseId ?? "");
  const [courseError, setCourseError] = useState(false);
  const [validation, setValidation] = useState("");
  const originalDate = project.dueDate
    ? dateKey(new Date(project.dueDate))
    : "";
  const today = dateKey(new Date());

  useEffect(() => {
    let current = true;
    void classesApi.listClasses().then(
      ({ items }) => {
        if (current) setCourses(items);
      },
      () => {
        if (current) setCourseError(true);
      },
    );
    return () => {
      current = false;
    };
  }, []);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const fields = new FormData(event.currentTarget);
    const title = String(fields.get("title") ?? "").trim();
    const date = String(fields.get("deadline") ?? "");
    if (!title || (date && date !== originalDate && date < today)) {
      setValidation(
        !title
          ? t("Enter a project title.", "أدخل عنوان المشروع.")
          : t(
              "Choose today or a later deadline.",
              "اختر اليوم أو موعدًا لاحقًا.",
            ),
      );
      return;
    }
    setValidation("");
    const description = String(fields.get("description") ?? "").trim() || null;
    const courseId = String(fields.get("course") ?? "") || null;
    const request: UpdateProjectRequest = {};
    if (title !== project.title) request.title = title;
    if (description !== project.description) request.description = description;
    if (courseId !== project.courseId) request.courseId = courseId;
    if (date !== originalDate)
      request.dueDate = date
        ? new Date(`${date}T23:59:59.999`).toISOString()
        : null;
    if (Object.keys(request).length) onSave(request);
    else onClose();
  }

  return (
    <ProjectWorkspaceDialog
      title={t("Edit project", "تعديل المشروع")}
      busy={busy}
      onClose={onClose}
      t={t}
    >
      <form className={styles.form} onSubmit={submit}>
        <label>
          {t("Title", "العنوان")}
          <input
            className={styles.field}
            name="title"
            defaultValue={project.title}
            required
            maxLength={255}
            disabled={busy}
          />
        </label>
        <label>
          {t("Description", "الوصف")}
          <textarea
            className={styles.field}
            name="description"
            defaultValue={project.description ?? ""}
            rows={3}
            disabled={busy}
          />
        </label>
        <label>
          {t("Course", "المقرر")}
          <select
            className={styles.field}
            name="course"
            value={selectedCourse}
            disabled={busy}
            onChange={(event) => setSelectedCourse(event.target.value)}
          >
            <option value="">{t("Personal project", "مشروع شخصي")}</option>
            {project.courseId &&
              !courses.some(({ id }) => id === project.courseId) && (
                <option value={project.courseId}>
                  {project.courseCode ?? t("Current course", "المقرر الحالي")}
                </option>
              )}
            {courses.map(({ id, code, name }) => (
              <option key={id} value={id}>
                {code ? `${code} · ` : ""}
                {name}
              </option>
            ))}
          </select>
        </label>
        {courseError && (
          <p className={styles.feedback} role="status">
            {t("Course options couldn’t be loaded.", "تعذّر تحميل المقررات.")}
          </p>
        )}
        <label>
          {t("Deadline", "الموعد النهائي")}
          <input
            className={styles.field}
            name="deadline"
            type="date"
            defaultValue={originalDate}
            min={originalDate && originalDate < today ? originalDate : today}
            disabled={busy}
          />
        </label>
        {(validation || error) && (
          <p className={styles.feedback} role="alert">
            {validation || error}
          </p>
        )}
        <div className={styles.dialogActions}>
          <button
            type="button"
            className={styles.button}
            onClick={onClose}
            disabled={busy}
          >
            {t("Cancel", "إلغاء")}
          </button>
          <button
            type="submit"
            className={`${styles.button} ${styles.primary}`}
            disabled={busy}
          >
            {busy
              ? t("Saving…", "جارٍ الحفظ…")
              : t("Save changes", "حفظ التعديلات")}
          </button>
        </div>
      </form>
    </ProjectWorkspaceDialog>
  );
}
