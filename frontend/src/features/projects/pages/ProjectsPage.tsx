import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import type { SupportedLocale } from "../../../config/env.config";
import type { ClassCardDto } from "../../../models/interfaces/classes.dto";
import { appPaths } from "../../../routing/appPaths";
import { ClassesApiService } from "../../../services/ClassesApiService";
import { NewProjectModal } from "../components/NewProjectModal";
import { ProjectInvitationsCard } from "../components/ProjectInvitationsCard";
import type { useProjectInvitations } from "../hooks/useProjectInvitations";
import { useProjectEventRevision } from "../hooks/useProjectEvents";
import { projectsApi } from "../services/projectsApi";
import type { ProjectSort } from "../services/projectsApi";
import type { ProjectStatus, ProjectSummary } from "../types/project.types";
import styles from "./ProjectsPage.module.css";

const classesApi = new ClassesApiService();
const deadlineFormat = new Intl.DateTimeFormat(undefined, {
  dateStyle: "medium",
});

function ProjectCard({
  project,
  courseLabel,
}: {
  project: ProjectSummary;
  courseLabel: string;
}) {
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
          {completed ? "Completed" : "Active"}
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
        {project.doneTasks} / {project.totalTasks} tasks done
      </span>
      <div className={styles.cardFooter}>
        {project.dueDate && (
          <time className={styles.pill} dateTime={project.dueDate}>
            Due {deadlineFormat.format(new Date(project.dueDate))}
          </time>
        )}
        <span className={styles.pill}>
          {project.docCount} {project.docCount === 1 ? "doc" : "docs"}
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

interface ProjectsPageProps {
  locale: SupportedLocale;
  invitations: ReturnType<typeof useProjectInvitations>;
}

export function ProjectsPage({ locale, invitations }: ProjectsPageProps) {
  const navigate = useNavigate();
  const [projects, setProjects] = useState<readonly ProjectSummary[]>([]);
  const [courses, setCourses] = useState<readonly ClassCardDto[]>([]);
  const [courseError, setCourseError] = useState(false);
  const [search, setSearch] = useState("");
  const [course, setCourse] = useState("");
  const [status, setStatus] = useState<"" | ProjectStatus>("");
  const [sort, setSort] = useState<ProjectSort>("recent");
  const [loading, setLoading] = useState(true);
  const [listError, setListError] = useState(false);
  const [reload, setReload] = useState(0);
  const liveRevision = useProjectEventRevision("PROJECT_CHANGED");
  const [showNewProject, setShowNewProject] = useState(false);
  const [lastInvitationResponse, setLastInvitationResponse] = useState<
    "accept" | "decline"
  >();
  const invitationMessages =
    locale === "ar"
      ? { accept: "تم قبول الدعوة.", decline: "تم رفض الدعوة." }
      : { accept: "Invitation accepted.", decline: "Invitation declined." };

  useEffect(() => {
    let current = true;
    classesApi.listClasses().then(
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

  useEffect(() => {
    let current = true;
    setLoading(true);
    setListError(false);
    const timer = window.setTimeout(
      async () => {
        try {
          const result = await projectsApi.list({
            search,
            courseId: course && course !== "personal" ? course : undefined,
            personalOnly: course === "personal",
            status: status || undefined,
            sort,
          });
          if (current) setProjects(result);
        } catch {
          if (current) setListError(true);
        } finally {
          if (current) setLoading(false);
        }
      },
      search ? 250 : 0,
    );
    return () => {
      current = false;
      window.clearTimeout(timer);
    };
  }, [search, course, status, sort, reload, liveRevision]);

  const courseLabels = new Map(
    courses.map(({ id, code, name }) => [id, code || name]),
  );
  const filtered = Boolean(search.trim() || course || status);

  function clearFilters() {
    setSearch("");
    setCourse("");
    setStatus("");
  }

  return (
    <main className={styles.page}>
      <header className={styles.header}>
        <div>
          <h1>Projects</h1>
          <p>Your course and personal projects, tasks, and shared docs.</p>
        </div>
        <button
          type="button"
          className={styles.primaryButton}
          onClick={() => setShowNewProject(true)}
        >
          + New project
        </button>
      </header>

      <ProjectInvitationsCard
        locale={locale}
        invitations={invitations.items}
        onRespond={async (projectId, action) => {
          await invitations.respond(projectId, action);
          setLastInvitationResponse(action);
          if (action === "accept") setReload((previous) => previous + 1);
        }}
      />
      {lastInvitationResponse && (
        <p className={styles.muted} role="status">
          {invitationMessages[lastInvitationResponse]}
        </p>
      )}
      {invitations.failed && (
        <div className={styles.pills}>
          <p role="alert" className={styles.muted}>
            {locale === "ar"
              ? "تعذّر تحميل دعوات المشاريع."
              : "Project invitations couldn’t be loaded."}
          </p>
          <button
            className={styles.secondaryButton}
            type="button"
            onClick={invitations.retry}
          >
            {locale === "ar" ? "إعادة المحاولة" : "Retry"}
          </button>
        </div>
      )}

      <div
        className={styles.filters}
        role="search"
        aria-label="Filter projects"
      >
        <label>
          Search projects
          <input
            type="search"
            className={styles.field}
            placeholder="Search by project title…"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
        </label>
        <label>
          Course
          <select
            className={styles.field}
            value={course}
            onChange={(event) => setCourse(event.target.value)}
          >
            <option value="">All projects</option>
            <option value="personal">Personal only</option>
            {courses.map(({ id, code, name }) => (
              <option key={id} value={id}>
                {code ? `${code} · ` : ""}
                {name}
              </option>
            ))}
          </select>
        </label>
        <label>
          Status
          <select
            className={styles.field}
            value={status}
            onChange={(event) =>
              setStatus(event.target.value as "" | ProjectStatus)
            }
          >
            <option value="">All statuses</option>
            <option value="ACTIVE">Active</option>
            <option value="COMPLETED">Completed</option>
          </select>
        </label>
        <label>
          Sort by
          <select
            className={styles.field}
            value={sort}
            onChange={(event) => setSort(event.target.value as ProjectSort)}
          >
            <option value="recent">Recently updated</option>
            <option value="dueDate">Nearest deadline</option>
            <option value="title">Title A–Z</option>
          </select>
        </label>
      </div>
      {courseError && (
        <p role="status" className={styles.muted}>
          Course options couldn’t be loaded.
        </p>
      )}

      <section aria-label="Project results" aria-busy={loading}>
        {loading ? (
          <p className={styles.empty} role="status">
            Loading projects…
          </p>
        ) : listError ? (
          <div className={styles.empty}>
            <p role="alert">Projects couldn’t be loaded.</p>
            <button
              type="button"
              className={styles.secondaryButton}
              onClick={() => setReload((value) => value + 1)}
            >
              Retry
            </button>
          </div>
        ) : projects.length ? (
          <div className={styles.grid}>
            {projects.map((project) => (
              <ProjectCard
                key={project.id}
                project={project}
                courseLabel={
                  project.courseId
                    ? (courseLabels.get(project.courseId) ?? "Course project")
                    : "Personal"
                }
              />
            ))}
          </div>
        ) : (
          <div className={styles.empty}>
            <h2>{filtered ? "No projects match" : "No projects yet"}</h2>
            {filtered ? (
              <button
                type="button"
                className={styles.secondaryButton}
                onClick={clearFilters}
              >
                Clear filters
              </button>
            ) : (
              <p>Create a project to plan tasks and share documents.</p>
            )}
          </div>
        )}
      </section>

      {showNewProject && (
        <NewProjectModal
          courses={courses}
          coursesUnavailable={courseError}
          selectedCourseId={courseLabels.has(course) ? course : ""}
          onClose={() => setShowNewProject(false)}
          onCreated={(project) =>
            navigate(`${appPaths.projects}/${encodeURIComponent(project.id)}`)
          }
        />
      )}
    </main>
  );
}
