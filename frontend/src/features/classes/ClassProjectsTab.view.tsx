import { useEffect, useState } from "react";
import { useAppConfig } from "../../controllers/AppConfigContext";
import type { ClassCardDto } from "../../models/interfaces/classes.dto";
import { NewProjectModal } from "../projects/components/NewProjectModal";
import { ProjectCard } from "../projects/components/ProjectCard";
import { useProjectEventRevision } from "../projects/hooks/useProjectEvents";
import gridStyles from "../projects/pages/ProjectsPage.module.css";
import { projectsApi } from "../projects/services/projectsApi";
import type { ProjectSummary } from "../projects/types/project.types";
import { getClassesStrings } from "./classes.strings";
import styles from "./ClassWorkspace.module.css";

interface Props {
  readonly course: Pick<ClassCardDto, "id" | "code" | "name">;
}

export function ClassProjectsTab({ course }: Props) {
  const { locale } = useAppConfig();
  const s = getClassesStrings(locale);
  const [projects, setProjects] = useState<readonly ProjectSummary[]>();
  const [failed, setFailed] = useState(false);
  const [revision, setRevision] = useState(0);
  const [showNewProject, setShowNewProject] = useState(false);
  const liveRevision = useProjectEventRevision("PROJECT_CHANGED");

  useEffect(() => {
    let current = true;
    void projectsApi
      .list({ courseId: course.id, search: "", sort: "recent" })
      .then(
        (items) => {
          if (current) {
            setProjects(items);
            setFailed(false);
          }
        },
        () => {
          if (current) setFailed(true);
        },
      );
    return () => {
      current = false;
    };
  }, [course.id, revision, liveRevision]);

  return (
    <section aria-label={s.tabs.projects}>
      <div className={styles.projectsActions}>
        <button
          type="button"
          className={gridStyles.primaryButton}
          onClick={() => setShowNewProject(true)}
        >
          {s.projects.create}
        </button>
      </div>
      {failed ? (
        <div className={styles.stateCard} role="alert">
          <p>{s.projects.error}</p>
          <button
            type="button"
            className={styles.clearBtn}
            onClick={() => {
              setFailed(false);
              setRevision((value) => value + 1);
            }}
          >
            {s.retry}
          </button>
        </div>
      ) : projects === undefined ? (
        <div className={styles.stateCard} role="status">
          <p>{s.projects.loading}</p>
        </div>
      ) : projects.length === 0 ? (
        <div className={styles.stateCard}>
          <p>{s.projects.empty}</p>
        </div>
      ) : (
        <div className={gridStyles.grid}>
          {projects.map((project) => (
            <ProjectCard
              key={project.id}
              project={project}
              courseLabel={course.code || course.name}
              locale={locale}
            />
          ))}
        </div>
      )}
      {showNewProject && (
        <NewProjectModal
          courses={[course]}
          coursesUnavailable={false}
          selectedCourseId={course.id}
          fixedCourse
          locale={locale}
          onClose={() => setShowNewProject(false)}
          onCreated={() => {
            setShowNewProject(false);
            setFailed(false);
            setRevision((value) => value + 1);
          }}
        />
      )}
    </section>
  );
}
