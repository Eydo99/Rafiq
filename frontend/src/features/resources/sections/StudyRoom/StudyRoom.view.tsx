import { useCallback } from "react";
import { useLocation } from "react-router-dom";
import { PdfViewerLink } from "../../PdfViewerLink";
import { sanitizeHref } from "../../../../config/security.util";
import type { ResourceSearchFilters } from "../../../../models/interfaces/resources.dto";
import { ResourcesApiService } from "../../../../services/ResourcesApiService";
import { resourceKindLabels } from "../../ResourceTypeSelect";
import { useResourceQuery } from "../../useResourceQuery";
import styles from "../../ResourcesPage.module.css";

interface Props {
  readonly service: ResourcesApiService;
  readonly filters?: ResourceSearchFilters;
  readonly onClear: () => void;
  readonly showClear?: boolean;
}

export function StudyRoom({
  service,
  filters,
  onClear,
  showClear = Boolean(filters),
}: Props) {
  const { search } = useLocation();
  const selected = new URLSearchParams(search).get("resource");
  const load = useCallback(
    () => service.getStudyRoom(filters),
    [service, filters],
  );
  const { state } = useResourceQuery(load);
  return (
    <section className={styles.panel} aria-labelledby="study-room-title">
      <div className={styles.panelHeading}>
        <h1 id="study-room-title" className={styles.panelTitle}>
          Study Room
        </h1>
        {showClear && (
          <button type="button" onClick={onClear}>
            Clear search and filters
          </button>
        )}
      </div>
      {state.status === "loading" && (
        <p role="status">Loading study materials…</p>
      )}
      {state.status === "error" && (
        <p role="status">No study materials to show right now.</p>
      )}
      {state.status === "ready" &&
        (state.data.length ? (
          <ul className={styles.searchResults}>
            {state.data.map((item) => {
              const href = sanitizeHref(item.resourceUrl ?? "");
              return (
                <li key={item.id}>
                  {href !== "#" ? (
                    <PdfViewerLink
                      href={href}
                      documentTitle={item.title}
                      resourceId={item.id}
                      aria-current={selected === item.id ? "true" : undefined}
                    >
                      <strong>{item.title}</strong>
                      <small>
                        {item.courseName} · {resourceKindLabels[item.kind]}
                      </small>
                    </PdfViewerLink>
                  ) : (
                    <p>
                      {item.title} · {item.courseName} ·{" "}
                      {resourceKindLabels[item.kind]}
                    </p>
                  )}
                </li>
              );
            })}
          </ul>
        ) : (
          <p role="status">
            {filters
              ? "No study materials match your search and filters."
              : "No study materials yet."}
          </p>
        ))}
    </section>
  );
}
