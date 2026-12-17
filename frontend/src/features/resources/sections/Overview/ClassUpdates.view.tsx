import { Link } from "react-router-dom";
import type { SupportedLocale } from "../../../../config/env.config";
import type { ResourceActivityDto } from "../../../../models/interfaces/resources.dto";
import { resourceDetailHref } from "../../resourceNavigation";
import type { SectionStatus } from "./ContinueCard.view";
import { getOverviewCopy } from "./overviewI18n";
import styles from "./ResourceOverview.module.css";

interface Props {
  readonly status: SectionStatus;
  readonly items: ReadonlyArray<ResourceActivityDto>;
  readonly locale: SupportedLocale;
  readonly onRetry: () => void;
}

function accentForKind(
  kind: string,
  index: number,
): "teal" | "saffron" | "brick" {
  if (kind === "lab") return "brick";
  if (kind === "past-paper" || kind === "reference" || index === 2)
    return "saffron";
  return "teal";
}

export function ClassUpdates({ status, items, locale, onRetry }: Props) {
  const copy = getOverviewCopy(locale);

  return (
    <section
      className={`${styles.card} ${styles.updatesCard}`}
      aria-labelledby="resource-class"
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
            <path d="M6 3h8l4 4v14H6z M14 3v5h4 M9 13h6 M9 17h4" />
          </svg>
        </span>
        <h2 id="resource-class">{copy.updatesHeading}</h2>
      </div>

      {status === "loading" ? (
        <div className={styles.stateBox} role="status">
          <div className={styles.skeletonBar} aria-hidden="true" />
          <p className={styles.empty}>{copy.updatesLoading}</p>
        </div>
      ) : status === "error" ? (
        <div className={styles.errorState}>
          <p className={styles.empty}>{copy.updatesError}</p>
          <button type="button" className={styles.retryBtn} onClick={onRetry}>
            {copy.retry}
          </button>
        </div>
      ) : items.length > 0 ? (
        <ul className={styles.list}>
          {items.map(({ id, resource, change }, index) => (
            <li key={id}>
              <Link
                className={styles.rowLink}
                to={resourceDetailHref(resource)}
              >
                <span
                  className={styles.updateSquareIcon}
                  data-accent={accentForKind(resource.kind, index)}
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
                    {resource.kind === "lecture" ? (
                      <>
                        <rect x="3" y="4" width="18" height="12" rx="2" />
                        <path d="M8 20h8M12 16v4" />
                      </>
                    ) : (
                      <path d="M7 3h7l4 4v14H7z M14 3v4h4 M10 12h5 M10 16h5" />
                    )}
                  </svg>
                </span>
                <div className={styles.description}>
                  <strong>{resource.title}</strong>
                  <small>{resource.courseName}</small>
                </div>
                <span className={styles.changePill} data-change={change}>
                  {change === "new" ? copy.badgeNew : copy.badgeUpdated}
                </span>
              </Link>
            </li>
          ))}
        </ul>
      ) : (
        <p className={styles.empty}>{copy.updatesEmpty}</p>
      )}
    </section>
  );
}
