import { useCallback } from "react";
import { useLocation } from "react-router-dom";
import { sanitizeHref } from "../../config/security.util";
import type { ResourceSearchFilters } from "../../models/interfaces/resources.dto";
import { ResourcesApiService } from "../../services/ResourcesApiService";
import { PdfViewerLink } from "./PdfViewerLink";
import { isSolvable, resourceDetailHref } from "./resourceNavigation";
import { useResourceQuery } from "./useResourceQuery";
import styles from "./ResourcesPage.module.css";

interface Props {
  readonly filters: ResourceSearchFilters;
  readonly service: ResourcesApiService;
  readonly onClear: () => void;
  readonly showClear?: boolean;
  readonly heading?: string;
}

export function ResourceSearch({
  filters,
  service,
  onClear,
  showClear = true,
  heading = "Search results",
}: Props) {
  const { search } = useLocation();
  const load = useCallback(async () => {
    if (
      process.env.NODE_ENV === "development" &&
      new URLSearchParams(search).get("preview") === "1"
    ) {
      const { searchOverviewPreview } =
        await import("./sections/Overview/overviewPreview");
      return searchOverviewPreview(filters);
    }
    return service.search(filters);
  }, [service, filters, search]);
  const { state } = useResourceQuery(load);

  return (
    <section className={styles.panel} aria-labelledby="resource-search-heading">
      <div className={styles.panelHeading}>
        <h1 id="resource-search-heading">{heading}</h1>
        {showClear && (
          <button type="button" onClick={onClear}>
            Clear search
          </button>
        )}
      </div>
      {state.status === "loading" && <p role="status">Searching resources…</p>}
      {state.status === "error" && (
        <p role="status">No search results to show right now.</p>
      )}
      {state.status === "ready" && (
        <>
          {state.data.items.length === 0 && (
            <p role="status">No resources match your search or filters.</p>
          )}
          <ul className={styles.searchResults}>
            {state.data.items.map((resource) => {
              const url = sanitizeHref(resource.resourceUrl ?? "");
              return (
                <li key={resource.id}>
                  <PdfViewerLink
                    href={url === "#" ? resourceDetailHref(resource) : url}
                    documentTitle={resource.title}
                    resourceId={resource.id}
                    solve={isSolvable(resource.kind)}
                  >
                    <strong>{resource.title}</strong>
                    <small>
                      {resource.courseName} · {resource.kind.replace("-", " ")}
                    </small>
                  </PdfViewerLink>
                </li>
              );
            })}
          </ul>
          {state.data.hasMore && (
            <p>
              More results are available. Narrow your search to find a specific
              resource.
            </p>
          )}
        </>
      )}
    </section>
  );
}
