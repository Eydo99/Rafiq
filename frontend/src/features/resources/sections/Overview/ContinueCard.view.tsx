import { Link } from "react-router-dom";
import type { SupportedLocale } from "../../../../config/env.config";
import type { ResourceResumeDto } from "../../../../models/interfaces/resources.dto";
import { resourceDetailHref } from "../../resourceNavigation";
import { getOverviewCopy, splitResumeHeading } from "./overviewI18n";
import styles from "./ResourceOverview.module.css";

export type SectionStatus = "loading" | "error" | "ready";

interface Props {
  readonly status: SectionStatus;
  readonly items: ReadonlyArray<ResourceResumeDto>;
  readonly locale: SupportedLocale;
  readonly onRetry: () => void;
}

export function ContinueCard({ status, items, locale, onRetry }: Props) {
  const copy = getOverviewCopy(locale);

  return (
    <section
      className={`${styles.card} ${styles.continueCard}`}
      aria-labelledby="resource-resume"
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
            <rect x="3" y="4" width="18" height="13" rx="2" />
            <path d="M8 21h8M12 17v4M7 9h6" />
          </svg>
        </span>
        <h2 id="resource-resume">{copy.continueHeading}</h2>
      </div>

      {status === "loading" ? (
        <div className={styles.stateBox} role="status">
          <div className={styles.skeletonBar} aria-hidden="true" />
          <p className={styles.empty}>{copy.continueLoading}</p>
        </div>
      ) : status === "error" ? (
        <div className={styles.errorState}>
          <p className={styles.empty}>{copy.continueError}</p>
          <button type="button" className={styles.retryBtn} onClick={onRetry}>
            {copy.retry}
          </button>
        </div>
      ) : items.length > 0 ? (
        <ul className={styles.list}>
          {items.map((item) => {
            const { resource, position, progressPercent } = item;
            const { badgeNumber, eyebrow, mainTitle } = splitResumeHeading(
              item,
              locale,
            );
            const computedPercent =
              progressPercent ??
              (position.total && position.total > 0
                ? Math.min(
                    100,
                    Math.round((position.current / position.total) * 100),
                  )
                : Math.min(85, Math.max(18, position.current * 10)));

            return (
              <li className={styles.resumeRow} key={resource.id}>
                <span
                  className={styles.archBadge}
                  data-kind={resource.kind}
                  aria-hidden="true"
                >
                  <svg
                    width="15"
                    height="15"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="2"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                  >
                    {resource.kind === "lecture" ? (
                      <>
                        <rect x="3" y="4" width="18" height="12" rx="2" />
                        <path d="M8 20h8M12 16v4" />
                      </>
                    ) : (
                      <path d="M7 3h7l4 4v14H7z M14 3v4h4 M10 12h5 M10 16h5" />
                    )}
                  </svg>
                  <b>{badgeNumber}</b>
                </span>

                <div className={styles.resumeBody}>
                  <small className={styles.eyebrowMeta}>{eyebrow}</small>
                  <strong className={styles.itemTitle}>{mainTitle}</strong>
                  <div
                    className={styles.progressTrack}
                    role="progressbar"
                    aria-label={copy.progressAria(resource.title)}
                    aria-valuemin={0}
                    aria-valuemax={100}
                    aria-valuenow={computedPercent}
                  >
                    <span
                      className={styles.progressFill}
                      style={{ width: `${computedPercent}%` }}
                    />
                  </div>
                </div>

                <Link
                  className={styles.resumeLink}
                  to={resourceDetailHref(resource)}
                  aria-label={copy.resumeAria(resource.title)}
                >
                  {copy.resumeButton}{" "}
                  <span className={styles.chevron} aria-hidden="true">
                    ›
                  </span>
                </Link>
              </li>
            );
          })}
        </ul>
      ) : (
        <p className={styles.empty}>{copy.continueEmpty}</p>
      )}
    </section>
  );
}
