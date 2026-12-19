import { useId, useRef } from "react";
import type { SupportedLocale } from "../../../config/env.config";
import type { ProjectDetail } from "../services/projectsApi";
import type { WorkspaceText } from "./ProjectWorkspaceDialog";
import styles from "../pages/ProjectWorkspacePage.module.css";

export type ProjectTab = "tasks" | "docs";
export type ProjectAction = "edit" | "collaborators" | "delete" | "leave";

interface Props {
  project: ProjectDetail;
  locale: SupportedLocale;
  tab: ProjectTab;
  onTabChange: (tab: ProjectTab) => void;
  onAction: (action: ProjectAction) => void;
  onStatusChange: () => void;
  busy: boolean;
  error: string;
  t: WorkspaceText;
}

export function ProjectHeader({
  project,
  locale,
  tab,
  onTabChange,
  onAction,
  onStatusChange,
  busy,
  error,
  t,
}: Props) {
  const menu = useRef<HTMLDetailsElement>(null);
  const ownerReason = useId();
  const accepted = project.members.filter(
    ({ status }) => status === "ACCEPTED",
  );
  const isOwner = project.viewerRole === "OWNER";
  const lastOwner =
    isOwner && accepted.filter(({ role }) => role === "OWNER").length <= 1;
  const active = project.status === "ACTIVE";
  const deadline =
    project.dueDate &&
    new Intl.DateTimeFormat(locale, { dateStyle: "medium" }).format(
      new Date(project.dueDate),
    );

  function closeMenu() {
    if (!menu.current) return;
    menu.current.open = false;
    menu.current.querySelector("summary")?.focus();
  }

  function openAction(action: ProjectAction) {
    closeMenu();
    onAction(action);
  }

  return (
    <header className={styles.headerPanel}>
      <div className={styles.headerTop}>
        <div className={styles.heading}>
          <div className={styles.pills}>
            <span className={styles.pill}>
              <bdi>
                {project.courseCode ??
                  (project.courseId
                    ? t("Course project", "مشروع مقرر")
                    : t("Personal", "شخصي"))}
              </bdi>
            </span>
            <span
              className={`${styles.pill} ${active ? styles.activePill : ""}`}
            >
              {active ? t("Active", "نشط") : t("Completed", "مكتمل")}
            </span>
            {deadline && project.dueDate && (
              <time className={styles.pill} dateTime={project.dueDate}>
                {t("Deadline", "الموعد النهائي")} {deadline}
              </time>
            )}
          </div>
          <h1 className={styles.title}>
            <bdi>{project.title}</bdi>
          </h1>
          {project.description && (
            <p className={styles.subtitle} dir="auto">
              {project.description}
            </p>
          )}
        </div>
        <div className={styles.headerActions}>
          <span
            className={styles.avatars}
            role="img"
            aria-label={accepted
              .map(({ username }) => `@${username}`)
              .join(", ")}
          >
            {accepted.slice(0, 3).map(({ userId, username }) => (
              <span key={userId} title={`@${username}`} aria-hidden="true">
                {username.charAt(0).toUpperCase()}
              </span>
            ))}
            {accepted.length > 3 && (
              <span aria-hidden="true">+{accepted.length - 3}</span>
            )}
          </span>
          <button
            type="button"
            className={styles.button}
            disabled={busy}
            onClick={() => onAction("collaborators")}
          >
            {t("Collaborators", "المتعاونون")}
          </button>
          <details
            ref={menu}
            className={styles.menu}
            onKeyDown={(event) => {
              if (event.key === "Escape" && menu.current?.open) closeMenu();
            }}
          >
            <summary
              className={styles.button}
              aria-label={t("Project actions", "إجراءات المشروع")}
            >
              ⋯
            </summary>
            <div className={styles.menuPanel}>
              {isOwner && (
                <>
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() => openAction("edit")}
                  >
                    {t("Edit project", "تعديل المشروع")}
                  </button>
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() => {
                      closeMenu();
                      onStatusChange();
                    }}
                  >
                    {active
                      ? t("Mark completed", "تحديد كمكتمل")
                      : t("Reopen project", "إعادة فتح المشروع")}
                  </button>
                  <button
                    type="button"
                    className={styles.dangerText}
                    disabled={busy}
                    onClick={() => openAction("delete")}
                  >
                    {t("Delete project", "حذف المشروع")}
                  </button>
                </>
              )}
              <button
                type="button"
                className={styles.dangerText}
                disabled={busy || lastOwner}
                aria-describedby={lastOwner ? ownerReason : undefined}
                onClick={() => openAction("leave")}
              >
                {t("Leave project", "مغادرة المشروع")}
              </button>
              {lastOwner && (
                <p id={ownerReason} className={styles.ownerNote}>
                  {t(
                    "You’re the last accepted owner. Another owner must accept before you can leave.",
                    "أنت آخر مالك مقبول. يجب أن يقبل مالك آخر الدعوة قبل المغادرة.",
                  )}
                </p>
              )}
            </div>
          </details>
        </div>
      </div>
      {busy && (
        <p className={styles.feedback} role="status">
          {t("Saving project…", "جارٍ حفظ المشروع…")}
        </p>
      )}
      {error && (
        <p className={styles.feedback} role="alert">
          {error}
        </p>
      )}
      <nav
        className={styles.tabs}
        aria-label={t("Project sections", "أقسام المشروع")}
      >
        {(
          [
            ["tasks", t("Tasks", "المهام")],
            ["docs", t("Docs", "الملفات")],
          ] as const
        ).map(([id, label]) => (
          <button
            key={id}
            type="button"
            className={`${styles.tabBtn} ${tab === id ? styles.tabBtnActive : ""}`}
            aria-current={tab === id ? "page" : undefined}
            onClick={() => onTabChange(id)}
          >
            {label}
          </button>
        ))}
      </nav>
    </header>
  );
}
