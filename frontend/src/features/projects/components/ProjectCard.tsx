import { Link } from "react-router-dom";
import type { SupportedLocale } from "../../../config/env.config";
import { appPaths } from "../../../routing/appPaths";
import type { ProjectSummary } from "../types/project.types";
import styles from "../pages/ProjectsPage.module.css";

const deadlineFormats = {
  en: new Intl.DateTimeFormat("en", { dateStyle: "medium" }),
  ar: new Intl.DateTimeFormat("ar", { dateStyle: "medium" }),
};

export function ProjectCard({
  project,
  courseLabel,
  locale,
}: {
  project: ProjectSummary;
  courseLabel: string;
  locale: SupportedLocale;
}) {
  const arabic = locale === "ar";
  const completed = project.status === "COMPLETED";
  const collaborators = project.collaborators.slice(0, 3);
  const extraCollaborators =
    project.collaborators.length - collaborators.length;

  return (
    <Link
      className={styles.card}
      to={`${appPaths.projects}/${encodeURIComponent(project.id)}`}
    >
      <div className={styles.pills}>
        <span className={styles.pill}>{courseLabel}</span>
        <span
          className={`${styles.pill} ${completed ? styles.completed : styles.active}`}
        >
          {completed
            ? arabic
              ? "مكتمل"
              : "Completed"
            : arabic
              ? "نشط"
              : "Active"}
        </span>
      </div>
      <h2>{project.title}</h2>
      {project.description && (
        <p className={styles.description}>{project.description}</p>
      )}
      <progress
        className={styles.progress}
        value={project.doneTasks}
        max={Math.max(project.totalTasks, 1)}
        aria-hidden="true"
      />
      <span className={styles.muted}>
        {project.doneTasks} / {project.totalTasks}{" "}
        {arabic ? "مهام منجزة" : "tasks done"}
      </span>
      <div className={styles.cardFooter}>
        {project.dueDate && (
          <time className={styles.pill} dateTime={project.dueDate}>
            {arabic ? "الموعد" : "Due"}{" "}
            {deadlineFormats[locale].format(new Date(project.dueDate))}
          </time>
        )}
        <span className={styles.pill}>
          {project.docCount}{" "}
          {arabic ? "ملفات" : project.docCount === 1 ? "doc" : "docs"}
        </span>
        {collaborators.length > 0 && (
          <span
            className={styles.avatars}
            role="img"
            aria-label={project.collaborators
              .map(({ username }) => `@${username}`)
              .join(", ")}
          >
            {collaborators.map(({ userId, username }) => (
              <span key={userId} title={`@${username}`} aria-hidden="true">
                {username.charAt(0).toUpperCase()}
              </span>
            ))}
            {extraCollaborators > 0 && (
              <span className={styles.extraAvatar} aria-hidden="true">
                +{extraCollaborators}
              </span>
            )}
          </span>
        )}
      </div>
    </Link>
  );
}
