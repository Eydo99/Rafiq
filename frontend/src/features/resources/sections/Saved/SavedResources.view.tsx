import { useCallback } from "react";
import { useLocation } from "react-router-dom";
import type { ResourceSearchFilters } from "../../../../models/interfaces/resources.dto";
import { ResourcesApiService } from "../../../../services/ResourcesApiService";
import pageStyles from "../../ResourcesPage.module.css";
import { useResourceQuery } from "../../useResourceQuery";
import { SavedLibrary } from "./SavedLibrary.view";

interface Props {
  readonly filters?: ResourceSearchFilters;
  readonly service: ResourcesApiService;
  readonly onClear: () => void;
}

export function SavedResources({ filters, service, onClear }: Props) {
  const { search } = useLocation();
  const preview =
    process.env.NODE_ENV === "development" &&
    new URLSearchParams(search).get("preview") === "1";
  const load = useCallback(async () => {
    if (process.env.NODE_ENV === "development" && preview) {
      return (await import("./savedPreview")).previewLibrary;
    }
    return service.getSavedLibrary();
  }, [preview, service]);
  const { state } = useResourceQuery(load);

  return (
    <section className={pageStyles.panel} aria-labelledby="saved-heading">
      <div className={pageStyles.panelHeading}>
        <h1 className={pageStyles.panelTitle} id="saved-heading">
          Saved
        </h1>
        {filters && (
          <button type="button" onClick={onClear}>
            Clear search and filters
          </button>
        )}
      </div>
      {state.status === "loading" && (
        <p role="status">Loading saved resources…</p>
      )}
      {state.status === "error" && (
        <p role="status">No saved resources to show right now.</p>
      )}
      {state.status === "ready" && (
        <SavedLibrary
          initialLibrary={state.data}
          filters={filters}
          service={service}
          preview={preview}
        />
      )}
    </section>
  );
}
