import { Link } from "react-router-dom";
import type { SupportedLocale } from "../../../../config/env.config";
import type { CourseOverviewDto } from "../../../../models/interfaces/resources.dto";
import { sheetsCourseToDoHref } from "../../resourceNavigation";
import type { SectionStatus } from "./ContinueCard.view";
import {
  formatWeekdayLong,
  getOverviewCopy,
  shortResourcePrefix,
} from "./overviewI18n";
import styles from "./ResourceOverview.module.css";

interface Props {
  readonly status: SectionStatus;
  readonly courses: ReadonlyArray<CourseOverviewDto>;
  readonly locale: SupportedLocale;
  readonly selectedCourseId: string;
  readonly onSelectCourse: (courseId: string) => void;
  readonly onRetry: () => void;
}

const ACCENTS = ["teal", "saffron", "brick"] as const;

export function CourseCards({
  status,
  courses,
  locale,
  selectedCourseId,
  onSelectCourse,
  onRetry,
}: Props) {
  const copy = getOverviewCopy(locale);

  return (
    <section
      className={`${styles.card} ${styles.fullSpanCard}`}
      aria-labelledby="resource-courses"
    >
      <div className={styles.cardHeader}>
        <span className={styles.sectionIcon} aria-hidden="true">
          <svg
            width="18"
            height="18"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <rect x="3" y="3" width="7" height="7" rx="1.5" />
            <rect x="14" y="3" width="7" height="7" rx="1.5" />
            <rect x="3" y="14" width="7" height="7" rx="1.5" />
            <rect x="14" y="14" width="7" height="7" rx="1.5" />
          </svg>
        </span>
        <h2 id="resource-courses">{copy.coursesHeading}</h2>
      </div>

      {status === "loading" ? (
        <div className={styles.stateBox} role="status">
          <div className={styles.skeletonBar} aria-hidden="true" />
          <p className={styles.empty}>{copy.coursesLoading}</p>
        </div>
      ) : status === "error" ? (
        <div className={styles.errorState}>
          <p className={styles.empty}>{copy.coursesError}</p>
          <button type="button" className={styles.retryBtn} onClick={onRetry}>
            {copy.retry}
          </button>
        </div>
      ) : courses.length > 0 ? (
        <div className={styles.courseGrid}>
          {courses.map((course, index) => {
            const accent = ACCENTS[index % ACCENTS.length];
            const isSelected = selectedCourseId === course.id;
            const nextDueText = course.nextDue
              ? `${shortResourcePrefix({
                  id: course.nextDue.resourceId,
                  kind: "sheet",
                  title: course.nextDue.title,
                  courseName: course.name,
                })}, ${formatWeekdayLong(course.nextDue.dueAt, locale)}`
              : copy.noUpcomingDeadlines;

            return (
              <article
                key={course.id}
                className={styles.courseItem}
                data-selected={isSelected}
              >
                <button
                  type="button"
                  className={styles.courseTopBtn}
                  onClick={() => onSelectCourse(isSelected ? "" : course.id)}
                  aria-pressed={isSelected}
                >
                  <span
                    className={styles.courseSquareIcon}
                    data-accent={accent}
                    aria-hidden="true"
                  >
                    <svg
                      width="16"
                      height="16"
                      viewBox="0 0 24 24"
                      fill="none"
                      stroke="currentColor"
                      strokeWidth="2"
                      strokeLinecap="round"
                      strokeLinejoin="round"
                    >
                      <rect x="3" y="4" width="18" height="12" rx="2" />
                      <path d="M8 20h8M12 16v4" />
                    </svg>
                  </span>
                  <span className={styles.courseHeadingText}>
                    {course.code && <small>{course.code}</small>}
                    <strong>{course.name}</strong>
                  </span>
                  <span className={styles.chevron} aria-hidden="true">
                    ›
                  </span>
                </button>

                <dl className={styles.courseStats}>
                  <div>
                    <dt>{copy.lecturesLabel}</dt>
                    <dd>
                      <strong>
                        {copy.lecturesValue(
                          course.lecturesOpened,
                          course.lecturesTotal,
                        )}
                      </strong>
                    </dd>
                  </div>
                  <div>
                    <dt>{copy.sheetsLabsLabel}</dt>
                    <dd>
                      <Link
                        className={styles.todoLink}
                        to={sheetsCourseToDoHref(course.id)}
                        aria-label={`${course.name} ${copy.sheetsLabsLabel} ${copy.toDoValue(course.sheetsLabsToDo)}`}
                      >
                        {copy.toDoValue(course.sheetsLabsToDo)}
                      </Link>
                    </dd>
                  </div>
                  <div className={styles.nextDueLine}>
                    <dt>{copy.nextDueLabel}</dt>
                    <dd>{nextDueText}</dd>
                  </div>
                </dl>
              </article>
            );
          })}
        </div>
      ) : (
        <p className={styles.empty}>{copy.coursesEmpty}</p>
      )}
    </section>
  );
}
