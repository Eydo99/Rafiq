import { FormEvent, useState } from "react";
import type { SavedFolderDto } from "../../../../models/interfaces/resources.dto";
import { SavedFolderTarget } from "./SavedFolderTarget";
import styles from "./SavedResources.module.css";

export type FolderSelection =
  { kind: "all" } | { kind: "unfiled" } | { kind: "folder"; id: string };

interface Props {
  readonly folders: ReadonlyArray<SavedFolderDto>;
  readonly selected: FolderSelection;
  readonly busy: boolean;
  readonly moving: boolean;
  readonly dragging: boolean;
  readonly onSelect: (selection: FolderSelection, draggedId?: string) => void;
  readonly onCreate: (name: string) => Promise<boolean>;
}

export function SavedFolders({
  folders,
  selected,
  busy,
  moving,
  dragging,
  onSelect,
  onCreate,
}: Props) {
  const [name, setName] = useState("");
  const [showForm, setShowForm] = useState(false);

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy || !name.trim()) return;
    if (await onCreate(name.trim())) {
      setName("");
      setShowForm(false);
    }
  }

  return (
    <aside className={styles.folders} aria-label="Saved folders">
      <div className={styles.folderHeading}>
        <h2>Folders</h2>
        <button
          className={styles.addFolder}
          type="button"
          aria-label="New folder"
          aria-expanded={showForm}
          aria-controls="new-saved-folder"
          onClick={() => setShowForm(!showForm)}
        >
          +
        </button>
      </div>
      {showForm && (
        <form
          id="new-saved-folder"
          className={styles.folderForm}
          onSubmit={save}
        >
          <label htmlFor="saved-folder-name">Folder name</label>
          <input
            id="saved-folder-name"
            maxLength={80}
            required
            value={name}
            onChange={(event) => setName(event.target.value)}
          />
          <button type="submit" disabled={busy || !name.trim()}>
            Create folder
          </button>
        </form>
      )}
      <ul>
        <li>
          <button
            type="button"
            aria-current={selected.kind === "all" ? "true" : undefined}
            onClick={() => onSelect({ kind: "all" })}
          >
            All saved
          </button>
        </li>
        <li>
          <SavedFolderTarget
            label="Unfiled"
            current={selected.kind === "unfiled"}
            moving={moving}
            dragging={dragging}
            onChoose={(id) => onSelect({ kind: "unfiled" }, id)}
          />
        </li>
        {folders.map((folder) => (
          <li key={folder.id}>
            <SavedFolderTarget
              label={folder.name}
              current={selected.kind === "folder" && selected.id === folder.id}
              moving={moving}
              dragging={dragging}
              onChoose={(id) => onSelect({ kind: "folder", id: folder.id }, id)}
            />
          </li>
        ))}
      </ul>
    </aside>
  );
}
