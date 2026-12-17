import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { useAppConfig } from "../../controllers/AppConfigContext";
import type {
  ClassCardDto,
  CourseStatus,
} from "../../models/interfaces/classes.dto";
import { ClassesApiService } from "../../services/ClassesApiService";
import {
  availableSemesters,
  filterAndSortClasses,
  type ClassSortKey,
} from "./classesFilterSort";
import { classWorkspaceHref } from "./classesNavigation";
import { formatClassDate, getClassesStrings } from "./classes.strings";
import styles from "./ClassesPage.module.css";

const defaultService = new ClassesApiService();

interface Props {
  readonly service?: ClassesApiService;
}

function PinIcon({ filled }: { readonly filled: boolean }) {
  return (
    <svg
      aria-hidden="true"
      width="18"
      height="18"
      viewBox="0 0 24 24"
      fill={filled ? "currentColor" : "none"}
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2" />
    </svg>
  );
}

export function ClassesPage({ service = defaultService }: Props) {
  const { locale, direction } = useAppConfig();
  const s = getClassesStrings(locale);
  const { search } = useLocation();
  const preview =
    process.env.NODE_ENV === "development" &&
    new URLSearchParams(search).get("preview") === "1";

  const [courses, setCourses] = useState<ReadonlyArray<ClassCardDto>>([]);
  const [status, setStatus] = useState<"loading" | "ready" | "error">(
    "loading",
  );
  const [pinError, setPinError] = useState<string | null>(null);
  const [pendingPinIds, setPendingPinIds] = useState<ReadonlySet<string>>(
    () => new Set(),
  );

  const [query, setQuery] = useState("");
  const [statusFilter, setStatusFilter] = useState<CourseStatus | "">("");
  const [semesterFilter, setSemesterFilter] = useState("");
  const [pinnedOnly, setPinnedOnly] = useState(false);
  const [sort, setSort] = useState<ClassSortKey>("pinned");

  const loadClasses = useCallback(async () => {
    setStatus("loading");
    setPinError(null);
    try {
      if (preview) {
        const mod = await import("./classesPreview");
        setCourses(mod.previewClasses);
      } else {
        const response = await service.listClasses();
        setCourses(response.items);
      }
      setStatus("ready");
    } catch {
      setStatus("error");
    }
  }, [preview, service]);

  useEffect(() => {
    void loadClasses();
  }, [loadClasses]);

  async function togglePin(course: ClassCardDto) {
    if (pendingPinIds.has(course.id)) return;
    const nextPinned = !course.isPinned;
    setPinError(null);
    setPendingPinIds((prev) => new Set(prev).add(course.id));
    setCourses((prev) =>
      prev.map((item) =>
        item.id === course.id ? { ...item, isPinned: nextPinned } : item,
      ),
    );

    try {
      if (!preview) {
        await service.setPinned(course.id, nextPinned);
      }
    } catch {
      setCourses((prev) =>
        prev.map((item) =>
          item.id === course.id ? { ...item, isPinned: course.isPinned } : item,
        ),
      );
      setPinError(s.pinError);
    } finally {
      setPendingPinIds((prev) => {
        const next = new Set(prev);
        next.delete(course.id);
        return next;
      });
    }
  }

  const semesters = useMemo(() => availableSemesters(courses), [courses]);
  const visibleCourses = useMemo(
    () =>
      filterAndSortClasses(courses, {
        query,
        status: statusFilter,
        semester: semesterFilter,
        pinnedOnly,
        sort,
      }),
    [courses, query, statusFilter, semesterFilter, pinnedOnly, sort],
  );

  const hasActiveFilters = Boolean(
    query.trim() || statusFilter || semesterFilter || pinnedOnly,
  );

  function clearAllFilters() {
    setQuery("");
    setStatusFilter("");
    setSemesterFilter("");
    setPinnedOnly(false);
  }

  return (
    <main
      className={styles.workspace}
      dir={direction}
      aria-labelledby="classes-page-title"
    >
      <header className={styles.header}>
        <div>
          <h1 id="classes-page-title">{s.pageTitle}</h1>
          <p className={styles.subtitle}>{s.pageSubtitle}</p>
        </div>
      </header>

      <section className={styles.controls} aria-label={s.searchLabel}>
        <label className={styles.controlField}>
          <span>{s.searchLabel}</span>
          <input
            type="search"
            value={query}
            placeholder={s.searchPlaceholder}
            onChange={(event) => setQuery(event.target.value)}
          />
        </label>

        <label className={styles.controlField}>
          <span>{s.statusFilterLabel}</span>
          <select
            className="themed-select"
            value={statusFilter}
            onChange={(event) =>
              setStatusFilter(event.target.value as CourseStatus | "")
            }
          >
            <option value="">{s.allStatuses}</option>
            {(["active", "upcoming", "completed", "archived"] as const).map(
              (value) => (
                <option key={value} value={value}>
                  {s.statuses[value]}
                </option>
              ),
            )}
          </select>
        </label>

        <label className={styles.controlField}>
          <span>{s.semesterFilterLabel}</span>
          <select
            className="themed-select"
            value={semesterFilter}
            onChange={(event) => setSemesterFilter(event.target.value)}
            disabled={semesters.length === 0}
          >
            <option value="">{s.allSemesters}</option>
            {semesters.map((sem) => (
              <option key={sem} value={sem}>
                {sem}
              </option>
            ))}
          </select>
        </label>

        <label className={styles.controlField}>
          <span>{s.sortLabel}</span>
          <select
            className="themed-select"
            value={sort}
            onChange={(event) => setSort(event.target.value as ClassSortKey)}
          >
            <option value="pinned">{s.sortOptions.pinned}</option>
            <option value="name-asc">{s.sortOptions.nameAsc}</option>
            <option value="name-desc">{s.sortOptions.nameDesc}</option>
            <option value="code">{s.sortOptions.code}</option>
            <option value="recent">{s.sortOptions.recent}</option>
          </select>
        </label>

        <div className={styles.controlActions}>
          <button
            type="button"
            className={styles.pinFilterBtn}
            aria-pressed={pinnedOnly}
            onClick={() => setPinnedOnly((prev) => !prev)}
          >
            {s.pinnedOnly}
          </button>
          {hasActiveFilters && (
            <button
              type="button"
              className={styles.clearBtn}
              onClick={clearAllFilters}
            >
              {s.clearFilters}
            </button>
          )}
        </div>
      </section>

      {pinError && (
        <div className={styles.errorBanner} role="alert">
          <span>{pinError}</span>
          <button
            type="button"
            className={styles.clearBtn}
            onClick={() => setPinError(null)}
          >
            ×
          </button>
        </div>
      )}

      {status === "loading" && (
        <div className={styles.stateCard} role="status">
          <p>{s.loadingClasses}</p>
        </div>
      )}

      {status === "error" && (
        <div className={styles.stateCard} role="alert">
          <p>{s.loadError}</p>
          <button
            type="button"
            className={styles.retryBtn}
            onClick={() => void loadClasses()}
          >
            {s.retry}
          </button>
        </div>
      )}

      {status === "ready" && courses.length === 0 && (
        <div className={styles.stateCard} role="status">
          <p>{s.emptyEnrolled}</p>
        </div>
      )}

      {status === "ready" &&
        courses.length > 0 &&
        visibleCourses.length === 0 && (
          <div className={styles.stateCard} role="status">
            <p>{s.emptyFiltered}</p>
            <button
              type="button"
              className={styles.clearBtn}
              onClick={clearAllFilters}
            >
              {s.clearFilters}
            </button>
          </div>
        )}

      {status === "ready" && visibleCourses.length > 0 && (
        <div className={styles.grid}>
          {visibleCourses.map((course) => {
            const termParts = [course.semester, course.academicYear].filter(
              Boolean,
            );
            return (
              <article
                key={course.id}
                className={styles.card}
                data-status={course.status}
                data-pinned={course.isPinned}
                aria-label={course.name}
              >
                <div className={styles.cardTop}>
                  <div className={styles.badges}>
                    {course.code && (
                      <span className={styles.codeBadge}>{course.code}</span>
                    )}
                    <span
                      className={styles.statusBadge}
                      data-status={course.status}
                    >
                      {s.statuses[course.status] ?? course.status}
                    </span>
                  </div>
                  <button
                    type="button"
                    className={styles.pinBtn}
                    aria-pressed={course.isPinned}
                    aria-label={
                      course.isPinned
                        ? `${s.unpinCourse}: ${course.name}`
                        : `${s.pinCourse}: ${course.name}`
                    }
                    title={course.isPinned ? s.unpinCourse : s.pinCourse}
                    disabled={pendingPinIds.has(course.id)}
                    onClick={() => void togglePin(course)}
                  >
                    <PinIcon filled={course.isPinned} />
                  </button>
                </div>

                <div>
                  <h2 className={styles.cardTitle}>
                    <Link to={classWorkspaceHref(course.id)}>
                      {course.name}
                    </Link>
                  </h2>
                  {termParts.length > 0 && (
                    <p className={styles.termLine}>{termParts.join(" · ")}</p>
                  )}
                </div>

                <dl className={styles.staffList}>
                  <div>
                    <dt>{s.lecturerLabel}</dt>
                    <dd>{course.lecturerName || s.notAssigned}</dd>
                  </div>
                  <div>
                    <dt>{s.tasLabel}</dt>
                    <dd>
                      {course.teachingAssistants.length > 0
                        ? course.teachingAssistants.join(", ")
                        : s.notAssigned}
                    </dd>
                  </div>
                </dl>

                {course.latestUpdate && (
                  <div
                    className={styles.updateBox}
                    data-important={course.latestUpdate.isImportant}
                  >
                    <div className={styles.updateHeader}>
                      <span>
                        {course.latestUpdate.isImportant
                          ? s.importantNotice
                          : s.recentUpdateLabel}
                      </span>
                      <time dateTime={course.latestUpdate.occurredAt}>
                        {formatClassDate(
                          course.latestUpdate.occurredAt,
                          locale,
                        )}
                      </time>
                    </div>
                    <strong>{course.latestUpdate.title}</strong>
                  </div>
                )}

                {course.nextDeadline && (
                  <p className={styles.deadlineLine}>
                    <strong>{s.upcomingDeadlineLabel}:</strong>{" "}
                    {course.nextDeadline.title} ·{" "}
                    <time dateTime={course.nextDeadline.dueAt}>
                      {formatClassDate(course.nextDeadline.dueAt, locale, true)}
                    </time>
                  </p>
                )}

                <div className={styles.cardFooter}>
                  <span className={styles.resourceCount}>
                    {s.resourceCount(course.resourceCount)}
                  </span>
                  <Link
                    className={styles.openLink}
                    to={classWorkspaceHref(course.id)}
                  >
                    {s.openClass}
                    <span aria-hidden="true">
                      {direction === "rtl" ? "←" : "→"}
                    </span>
                  </Link>
                </div>
              </article>
            );
          })}
        </div>
      )}
    </main>
  );
}
