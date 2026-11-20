import { useCallback } from "react";
import type { ResourceSearchFilters } from "../../models/interfaces/resources.dto";
import { ResourcesApiService } from "../../services/ResourcesApiService";
import { resourceDetailHref } from "./resourceNavigation";
import { useResourceQuery } from "./useResourceQuery";
import styles from "./ResourcesPage.module.css";

interface Props {
  readonly filters: ResourceSearchFilters;
  readonly service: ResourcesApiService;
  readonly onClear: () => void;
}

export function ResourceSearch({ filters, service, onClear }: Props) {
  const load = useCallback(async () => {
    if (
      process.env.NODE_ENV === "development" &&
      new URLSearchParams(window.location.search).get("preview") === "1"
    ) {
      const { searchOverviewPreview } =
        await import("./sections/Overview/overviewPreview");
      return searchOverviewPreview(filters);
    }
    return service.search(filters);
  }, [service, filters]);
  const { state, retry } = useResourceQuery(load);

  return (
    <section className={styles.panel} aria-labelledby="resource-search-heading">
      <div className={styles.panelHeading}>
        <h1 id="resource-search-heading">Search results</h1>
        <button type="button" onClick={onClear}>
          Clear search
        </button>
      </div>
      {state.status === "loading" && <p role="status">Searching resources…</p>}
      {state.status === "error" && (
        <div role="alert">
          <p>Search is currently unavailable.</p>
          <button type="button" onClick={retry}>
            Try again
          </button>
        </div>
      )}
      {state.status === "ready" && (
        <>
          {state.data.items.length === 0 && (
            <p role="status">No resources match your search or filters.</p>
          )}
          <ul className={styles.searchResults}>
            {state.data.items.map((resource) => (
              <li key={resource.id}>
                <a href={resourceDetailHref(resource)}>
                  <strong>{resource.title}</strong>
                  <small>
                    {resource.courseName} · {resource.kind.replace("-", " ")}
                  </small>
                </a>
              </li>
            ))}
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
