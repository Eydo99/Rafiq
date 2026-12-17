import { useCallback } from "react";
import { useLocation } from "react-router-dom";
import { AppLink } from "../../../../routing/AppLink";
import { PdfViewerLink } from "../../PdfViewerLink";
import { sanitizeHref } from "../../../../config/security.util";
import type {
  SheetLabDto,
  SheetLabFilters,
} from "../../../../models/interfaces/resources.dto";
import { ResourcesApiService } from "../../../../services/ResourcesApiService";
import { useResourceQuery } from "../../useResourceQuery";
import pageStyles from "../../ResourcesPage.module.css";
import styles from "./SheetsLabs.module.css";

const dateFormat = new Intl.DateTimeFormat(undefined, {
  year: "numeric",
  month: "short",
  day: "numeric",
  hour: "numeric",
  minute: "2-digit",
});

function DateValue({ value }: { value: string | null }) {
  if (!value) return <>—</>;
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? (
    <>—</>
  ) : (
    <time dateTime={value}>{dateFormat.format(date)}</time>
  );
}

function AssignmentLink({
  href,
  action,
  label,
  documentTitle,
  resourceId,
}: {
  href: string;
  action: "open" | "submit";
  label?: string | null;
  documentTitle?: string;
  resourceId?: string;
}) {
  const customLabel = label?.trim();
  const content = (
    <>
      <svg
        aria-hidden="true"
        width="16"
        height="16"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        strokeWidth="2"
        strokeLinecap="round"
        strokeLinejoin="round"
      >
        {action === "open" ? (
          <path d="M6 3h8l4 4v14H6z M14 3v5h4 M9 12h6 M9 16h6" />
        ) : customLabel ? (
          <path d="M10 13a5 5 0 0 0 7 0l3-3a5 5 0 0 0-7-7l-2 2 M14 11a5 5 0 0 0-7 0l-3 3a5 5 0 0 0 7 7l2-2" />
        ) : (
          <path d="M12 16V3 M7 8l5-5 5 5 M5 16v5h14v-5" />
        )}
      </svg>
      {customLabel || (action === "open" ? "Open" : "Submit")}
    </>
  );
  if (action === "open") {
    return (
      <PdfViewerLink
        className={styles.action}
        data-action={action}
        href={href}
        documentTitle={documentTitle}
        resourceId={resourceId}
        solve
      >
        {content}
      </PdfViewerLink>
    );
  }
  return (
    <AppLink className={styles.action} data-action={action} href={href}>
      {content}
    </AppLink>
  );
}

function SheetLabRow({ item }: { item: SheetLabDto }) {
  const resourceUrl = item.resourceUrl && sanitizeHref(item.resourceUrl);
  const submissionUrl = item.submissionUrl && sanitizeHref(item.submissionUrl);
  const submitted = item.submissionStatus === "submitted";

  return (
    <li className={styles.row}>
      <div className={styles.title}>
        <p>
          {item.kind === "sheet" ? "Sheet" : "Lab"} · {item.courseName}
        </p>
        <h2>{item.title}</h2>
      </div>
      <p className={styles.status} data-submitted={submitted}>
        {submitted ? "Submitted" : "Unsubmitted"}
      </p>
      <dl className={styles.dates}>
        <div>
          <dt>Due</dt>
          <dd>
            <DateValue value={item.dueAt} />
          </dd>
        </div>
        {submitted && item.submittedAt && (
          <div>
            <dt>Submitted on</dt>
            <dd>
              <DateValue value={item.submittedAt} />
            </dd>
          </div>
        )}
      </dl>
      <div className={styles.links}>
        {resourceUrl && resourceUrl !== "#" ? (
          <AssignmentLink
            href={resourceUrl}
            action="open"
            documentTitle={item.title}
            resourceId={item.id}
          />
        ) : (
          <span>No resource link provided</span>
        )}
        {submissionUrl && submissionUrl !== "#" ? (
          <AssignmentLink
            href={submissionUrl}
            action="submit"
            label={item.submissionLabel}
          />
        ) : (
          <button className={styles.action} type="button" disabled>
            TBD
          </button>
        )}
      </div>
    </li>
  );
}

interface Props {
  readonly filters?: SheetLabFilters;
  readonly service: ResourcesApiService;
  readonly onClear: () => void;
  readonly showClear?: boolean;
  readonly heading?: string;
  readonly emptyMessage?: string;
  readonly errorMessage?: string;
  readonly loadingMessage?: string;
  readonly listAriaLabel?: string;
}

export function SheetsLabs({
  filters,
  service,
  onClear,
  showClear = Boolean(filters),
  heading = "Sheets & Labs",
  emptyMessage,
  errorMessage = "No sheets or labs to show right now.",
  loadingMessage = "Loading sheets and labs…",
  listAriaLabel = "Assignments",
}: Props) {
  const { search } = useLocation();
  const load = useCallback(async () => {
    if (
      process.env.NODE_ENV === "development" &&
      new URLSearchParams(search).get("preview") === "1"
    ) {
      const { getSheetsLabsPreview } = await import("./sheetsLabsPreview");
      return getSheetsLabsPreview(filters);
    }
    return service.getSheetsAndLabs(filters);
  }, [service, filters, search]);
  const { state } = useResourceQuery(load);

  return (
    <section className={pageStyles.panel} aria-labelledby="sheets-labs-heading">
      <div className={pageStyles.panelHeading}>
        <h1 className={pageStyles.panelTitle} id="sheets-labs-heading">
          {heading}
        </h1>
        {showClear && (
          <button type="button" onClick={onClear}>
            Clear search and filters
          </button>
        )}
      </div>
      {state.status === "loading" && (
        <p role="status">{loadingMessage}</p>
      )}
      {state.status === "error" && (
        <p className={styles.message} role="status">
          {errorMessage}
        </p>
      )}
      {state.status === "ready" &&
        (state.data.items.length ? (
          <ul
            className={`${styles.list} themed-scrollbar`}
            tabIndex={0}
            aria-label={listAriaLabel}
          >
            {state.data.items.map((item) => (
              <SheetLabRow key={item.id} item={item} />
            ))}
          </ul>
        ) : (
          <p className={styles.message} role="status">
            {emptyMessage ??
              (filters
                ? "No sheets or labs match your search and filters."
                : "You’re all caught up.")}
          </p>
        ))}
    </section>
  );
}
