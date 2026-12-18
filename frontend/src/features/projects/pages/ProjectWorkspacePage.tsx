import { Link, useParams, useSearchParams } from "react-router-dom";
import { appPaths } from "../../../routing/appPaths";
import { ProjectDocsTab } from "../docs/ProjectDocsTab";
import { ProjectTasksTab } from "../tasks/ProjectTasksTab";
import styles from "./ProjectWorkspacePage.module.css";

type ProjectTab = "tasks" | "docs";

export function ProjectWorkspacePage() {
  const { projectId = "" } = useParams<{ projectId: string }>();
  const [searchParams, setSearchParams] = useSearchParams();
  const rawTab = searchParams.get("tab");
  const activeTab: ProjectTab = rawTab === "docs" ? "docs" : "tasks";

  const selectTab = (tab: ProjectTab) => {
    setSearchParams({ tab }, { replace: true });
  };

  return (
    <main className={styles.workspace}>
      <Link to={appPaths.projects} className={styles.backLink}>
        ← Back to Projects
      </Link>

      <header className={styles.headerPanel}>
        <div>
          <h1 className={styles.title}>Project Workspace</h1>
          <p className={styles.subtitle}>Project ID: {projectId}</p>
        </div>

        <div
          className={styles.tabs}
          role="tablist"
          aria-label="Project sections"
        >
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === "tasks"}
            className={`${styles.tabBtn} ${
              activeTab === "tasks" ? styles.tabBtnActive : ""
            }`}
            onClick={() => selectTab("tasks")}
          >
            Tasks
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === "docs"}
            className={`${styles.tabBtn} ${
              activeTab === "docs" ? styles.tabBtnActive : ""
            }`}
            onClick={() => selectTab("docs")}
          >
            Docs
          </button>
        </div>
      </header>

      <div className={styles.tabPanel} role="tabpanel">
        {activeTab === "docs" ? (
          <ProjectDocsTab projectId={projectId} />
        ) : (
          <ProjectTasksTab projectId={projectId} />
        )}
      </div>
    </main>
  );
}
