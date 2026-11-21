import { useState } from "react";
import type {
  ResourceSearchFilters,
  SavedLibraryDto,
  SavedResourceDto,
} from "../../../../models/interfaces/resources.dto";
import { ResourcesApiService } from "../../../../services/ResourcesApiService";
import { FolderSelection, SavedFolders } from "./SavedFolders.view";
import { SavedResourceRow } from "./SavedResourceRow.view";
import styles from "./SavedResources.module.css";

interface LibraryProps {
  readonly initialLibrary: SavedLibraryDto;
  readonly service: ResourcesApiService;
  readonly filters?: ResourceSearchFilters;
  readonly preview: boolean;
}

export function SavedLibrary({
  initialLibrary,
  service,
  filters,
  preview,
}: LibraryProps) {
  const [library, setLibrary] = useState(initialLibrary);
  const [folder, setFolder] = useState<FolderSelection>({ kind: "all" });
  const [moving, setMoving] = useState<{
    id: string;
    method: "drag" | "pick";
  }>();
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

  function placeInFolder(destination: FolderSelection, draggedId?: string) {
    if (destination.kind === "all") {
      setFolder(destination);
      setMoving(undefined);
      return;
    }
    if (moving?.method === "drag" && moving.id !== draggedId) return;
    const item = library.items.find(({ id }) => id === moving?.id);
    setMoving(undefined);
    if (!item) {
      setFolder(destination);
      return;
    }
    void move(item, destination.kind === "folder" ? destination.id : null);
  }

  return (
    <div
      className={styles.library}
      onKeyDown={(event) => {
        if (event.key === "Escape") setMoving(undefined);
      }}
    >
      <SavedFolders
        folders={library.folders}
        selected={folder}
        busy={busy}
        moving={Boolean(moving)}
        dragging={moving?.method === "drag"}
        onSelect={placeInFolder}
        onCreate={createFolder}
      />
      <div className={styles.results}>
        <h2>{folderName}</h2>
        {moving?.method === "pick" && (
          <p className={styles.message} role="status">
            Choose a folder or Unfiled. Press Escape to cancel.
          </p>
        )}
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
                movable={!busy && library.folders.length > 0}
                picked={moving?.id === item.id}
                onPick={() =>
                  setMoving(
                    moving?.id === item.id
                      ? undefined
                      : { id: item.id, method: "pick" },
                  )
                }
                onDragStart={() => setMoving({ id: item.id, method: "drag" })}
                onDragEnd={() => setMoving(undefined)}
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
