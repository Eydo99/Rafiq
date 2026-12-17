import { Link } from "react-router-dom";
import type { SupportedLocale } from "../../../../config/env.config";
import type { ResourceDeadlineDto } from "../../../../models/interfaces/resources.dto";
import { resourceDetailHref } from "../../resourceNavigation";
import type { SectionStatus } from "./ContinueCard.view";
import {
  formatDueDateShort,
  getOverviewCopy,
  shortResourcePrefix,
} from "./overviewI18n";
import styles from "./ResourceOverview.module.css";

interface Props {
  readonly status: SectionStatus;
  readonly items: ReadonlyArray<ResourceDeadlineDto>;
  readonly locale: SupportedLocale;
  readonly onRetry: () => void;
}

export function DueSoonCard({ status, items, locale, onRetry }: Props) {
  const copy = getOverviewCopy(locale);

  return (
    <section
      className={`${styles.card} ${styles.dueCard}`}
      aria-labelledby="resource-due"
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
            <circle cx="12" cy="12" r="9" />
            <path d="M12 7v5l3 2" />
          </svg>
        </span>
        <h2 id="resource-due">{copy.dueHeading}</h2>
      </div>

      {status === "loading" ? (
        <div className={styles.stateBox} role="status">
          <div className={styles.skeletonBar} aria-hidden="true" />
          <p className={styles.empty}>{copy.dueLoading}</p>
        </div>
      ) : status === "error" ? (
        <div className={styles.errorState}>
          <p className={styles.empty}>{copy.dueError}</p>
          <button type="button" className={styles.retryBtn} onClick={onRetry}>
            {copy.retry}
          </button>
        </div>
      ) : items.length > 0 ? (
        <ul className={styles.list}>
          {items.map(({ resource, dueAt, overdue }) => {
            const isOverdue = overdue ?? new Date(dueAt).getTime() < Date.now();
            return (
              <li key={resource.id}>
                <Link
                  className={styles.rowLink}
                  to={resourceDetailHref(resource)}
                >
                  <span
                    className={styles.dueDot}
                    data-overdue={isOverdue}
                    aria-hidden="true"
                  />
                  <div className={styles.description}>
                    <strong>{shortResourcePrefix(resource)}</strong>
                    <small>{resource.courseName}</small>
                  </div>
                  {isOverdue ? (
                    <span className={styles.overduePill}>
                      {copy.overdueBadge}
                    </span>
                  ) : (
                    <time className={styles.dueDate} dateTime={dueAt}>
                      {formatDueDateShort(dueAt, locale)}
                    </time>
                  )}
                </Link>
              </li>
            );
          })}
        </ul>
      ) : (
        <p className={styles.empty}>{copy.dueEmpty}</p>
      )}
    </section>
  );
}
