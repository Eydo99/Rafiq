import { useCallback, useState } from "react";
import type {
  ResourceSearchFilters,
  SavedLibraryDto,
  SavedResourceDto,
} from "../../../../models/interfaces/resources.dto";
import { ResourcesApiService } from "../../../../services/ResourcesApiService";
import pageStyles from "../../ResourcesPage.module.css";
import { useResourceQuery } from "../../useResourceQuery";
import { FolderSelection, SavedFolders } from "./SavedFolders.view";
import { SavedResourceRow } from "./SavedResourceRow.view";
import styles from "./SavedResources.module.css";

interface Props {
  readonly filters?: ResourceSearchFilters;
  readonly service: ResourcesApiService;
  readonly onClear: () => void;
}

export function SavedResources({ filters, service, onClear }: Props) {
  const preview =
    process.env.NODE_ENV === "development" &&
    new URLSearchParams(window.location.search).get("preview") === "1";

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

interface LibraryProps {
  readonly initialLibrary: SavedLibraryDto;
  readonly service: ResourcesApiService;
  readonly filters?: ResourceSearchFilters;
  readonly preview: boolean;
}

function SavedLibrary({
  initialLibrary,
  service,
  filters,
  preview,
}: LibraryProps) {
  const [library, setLibrary] = useState(initialLibrary);
  const [folder, setFolder] = useState<FolderSelection>({ kind: "all" });
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const query = filters?.query.toLocaleLowerCase();
  const items = library.items.filter(
    (item) =>
      (folder.kind === "all" ||
        item.folderId === (folder.kind === "unfiled" ? null : folder.id)) &&
      (!query || item.resource.title.toLocaleLowerCase().includes(query)) &&
      (!filters?.kind || item.resource.kind === filters.kind) &&
      (!filters?.courseId || item.courseId === filters.courseId),
  );
  const folderName =
    folder.kind === "folder"
      ? library.folders.find(({ id }) => id === folder.id)?.name
      : folder.kind === "unfiled"
        ? "Unfiled"
        : "All saved";

  async function createFolder(name: string) {
    if (busy) return false;
    if (
      library.folders.some(
        (entry) => entry.name.toLocaleLowerCase() === name.toLocaleLowerCase(),
      )
    ) {
      setMessage("A folder with that name already exists.");
      return false;
    }
    setBusy(true);
    setMessage("");
    try {
      const created =
        process.env.NODE_ENV === "development" && preview
          ? { id: crypto.randomUUID(), name }
          : await service.createSavedFolder(name);
      setLibrary((current) => ({
        ...current,
        folders: [...current.folders, created],
      }));
      setMessage(`Created ${created.name}.`);
      return true;
    } catch {
      setMessage(
        "Your folder wasn’t created. Your saved resources are still here.",
      );
      return false;
    } finally {
      setBusy(false);
    }
  }

  async function move(item: SavedResourceDto, folderId: string | null) {
    if (busy || item.folderId === folderId) return;
    setBusy(true);
    setMessage("");
    try {
      const moved =
        process.env.NODE_ENV === "development" && preview
          ? { ...item, folderId }
          : await service.moveSavedResource(item.id, folderId);
      setLibrary((current) => ({
        ...current,
        items: current.items.map((entry) =>
          entry.id === moved.id ? moved : entry,
        ),
      }));
      const destination =
        library.folders.find(({ id }) => id === moved.folderId)?.name ??
        "Unfiled";
      setMessage(`${item.resource.title} moved to ${destination}.`);
    } catch {
      setMessage("This resource stayed in its current folder.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className={styles.library}>
      <SavedFolders
        folders={library.folders}
        selected={folder}
        busy={busy}
        onSelect={setFolder}
        onCreate={createFolder}
      />
      <div className={styles.results}>
        <h2>{folderName}</h2>
        {message && (
          <p className={styles.message} role="status">
            {message}
          </p>
        )}
        {items.length ? (
          <ul
            className={`${styles.list} themed-scrollbar`}
            tabIndex={0}
            aria-label="Saved resources"
          >
            {items.map((item) => (
              <SavedResourceRow
                key={item.id}
                item={item}
                folders={library.folders}
                busy={busy}
                onMove={move}
              />
            ))}
          </ul>
        ) : (
          <p className={styles.message}>
            {filters
              ? "No saved resources match your search and filters."
              : folder.kind === "all"
                ? "No saved resources yet."
                : "No saved resources in this folder yet."}
          </p>
        )}
      </div>
    </div>
  );
}
