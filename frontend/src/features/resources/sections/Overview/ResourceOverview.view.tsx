import { useCallback } from "react";
import { Link, useLocation } from "react-router-dom";
import type { ResourceOverviewResponseDto } from "../../../../models/interfaces/resources.dto";
import { ResourcesApiService } from "../../../../services/ResourcesApiService";
import { resourceDetailHref } from "../../resourceNavigation";
import { useResourceQuery } from "../../useResourceQuery";
import styles from "./ResourceOverview.module.css";
const deadlineFormat = new Intl.DateTimeFormat(undefined, {
  dateStyle: "medium",
  timeStyle: "short",
});

function ResumeCard({
  continuing,
  message,
}: Pick<ResourceOverviewResponseDto, "continuing"> & {
  readonly message: string;
}) {
  return (
    <section className={styles.card} aria-labelledby="resource-resume">
      <h2 id="resource-resume">Continue where you left off</h2>
      {continuing.length ? (
        <ul>
          {continuing.map(({ resource, position, progressPercent }) => (
            <li className={styles.resumeRow} key={resource.id}>
              <span className={styles.badge} data-kind={resource.kind}>
                {resource.kind}
              </span>
              <div className={styles.description}>
                <small>
                  {resource.courseName} ·{" "}
                  {position.kind === "page"
                    ? `Page ${position.current}${position.total === null ? "" : ` of ${position.total}`}`
                    : `Problem ${position.current}`}
                </small>
                <strong>{resource.title}</strong>
                {progressPercent !== null && (
                  <progress
                    aria-label={`Progress for ${resource.title}`}
                    value={progressPercent}
                    max={100}
                  />
                )}
              </div>
              <Link
                className={styles.resumeLink}
                to={resourceDetailHref(resource)}
                aria-label={`Resume ${resource.title}`}
              >
                Resume <span aria-hidden="true">→</span>
              </Link>
            </li>
          ))}
        </ul>
      ) : (
        <p className={styles.empty}>{message}</p>
      )}
    </section>
  );
}

function DueSoonCard({
  dueSoon,
  message,
}: Pick<ResourceOverviewResponseDto, "dueSoon"> & {
  readonly message: string;
}) {
  return (
    <section className={styles.card} aria-labelledby="resource-due">
      <h2 id="resource-due">Due soon</h2>
      {dueSoon.length ? (
        <ul>
          {dueSoon.map(({ resource, dueAt }) => (
            <li key={resource.id}>
              <Link
                className={styles.rowLink}
                to={resourceDetailHref(resource)}
              >
                <span
                  className={styles.marker}
                  data-kind={resource.kind}
                  aria-hidden="true"
                />
                <div className={styles.description}>
                  <strong>{resource.title}</strong>
                  <small>
                    {resource.courseName} · {resource.kind}
                  </small>
                </div>
                <time dateTime={dueAt}>
                  {deadlineFormat.format(new Date(dueAt))}
                </time>
              </Link>
            </li>
          ))}
        </ul>
      ) : (
        <p className={styles.empty}>{message}</p>
      )}
    </section>
  );
}

function ClassActivityCard({
  classActivity,
  message,
}: Pick<ResourceOverviewResponseDto, "classActivity"> & {
  readonly message: string;
}) {
  return (
    <section className={styles.card} aria-labelledby="resource-class">
      <h2 id="resource-class">New from your class</h2>
      {classActivity.length ? (
        <ul>
          {classActivity.map(({ id, resource, change }) => (
            <li key={id}>
              <Link
                className={styles.rowLink}
                to={resourceDetailHref(resource)}
              >
                <span className={styles.badge} data-kind={resource.kind}>
                  {resource.kind.replace("-", " ")}
                </span>
                <div className={styles.description}>
                  <strong>{resource.title}</strong>
                  <small>{resource.courseName}</small>
                </div>
                <span className={styles.change}>
                  {change === "new" ? "New" : "Updated"}
                </span>
              </Link>
            </li>
          ))}
        </ul>
      ) : (
        <p className={styles.empty}>{message}</p>
      )}
    </section>
  );
}

export function ResourceOverview({
  service,
}: {
  readonly service: ResourcesApiService;
}) {
  const { search } = useLocation();
  const load = useCallback(async () => {
    if (
      process.env.NODE_ENV === "development" &&
      new URLSearchParams(search).get("preview") === "1"
    ) {
      const { getOverviewPreview } = await import("./overviewPreview");
      return getOverviewPreview();
    }
    return service.getOverview();
  }, [search, service]);
  const { state } = useResourceQuery(load);
  const data = state.status === "ready" ? state.data : undefined;
  const displayName = data?.displayName;
  return (
    <>
      <header className={styles.heading}>
        <div>
          <h1>{displayName ? `Welcome, ${displayName}` : "Resources"}</h1>
          <p>Pick up where you left off or see what’s due next.</p>
        </div>
        <p className={styles.privacy}>Your notes and solutions are private</p>
      </header>
      <div className={styles.grid} aria-busy={state.status === "loading"}>
        <ResumeCard
          continuing={data?.continuing ?? []}
          message={
            state.status === "loading"
              ? "Checking your progress…"
              : "No recent study activity to show."
          }
        />
        <DueSoonCard
          dueSoon={data?.dueSoon ?? []}
          message={
            state.status === "loading"
              ? "Checking upcoming deadlines…"
              : data
                ? "You’re all caught up."
                : "No upcoming deadlines to show."
          }
        />
        <ClassActivityCard
          classActivity={data?.classActivity ?? []}
          message={
            state.status === "loading"
              ? "Checking for class updates…"
              : "No class updates to show."
          }
        />
      </div>
    </>
  );
}
