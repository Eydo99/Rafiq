import { sanitizeHref } from "../../../../config/security.util";
import type {
  SavedFolderDto,
  SavedResourceDto,
} from "../../../../models/interfaces/resources.dto";
import { resourceDetailHref } from "../../resourceNavigation";
import { resourceKindLabels } from "../../ResourceTypeSelect";
import { ResourceKindIcon } from "./ResourceKindIcon";
import styles from "./SavedResources.module.css";

interface Props {
  readonly item: SavedResourceDto;
  readonly folders: ReadonlyArray<SavedFolderDto>;
  readonly busy: boolean;
  readonly onMove: (item: SavedResourceDto, folderId: string | null) => void;
}

export function SavedResourceRow({ item, folders, busy, onMove }: Props) {
  const { resource } = item;
  const openUrl = item.openUrl ? sanitizeHref(item.openUrl) : "#";

  return (
    <li className={styles.row}>
      <span className={styles.kindIcon} data-kind={resource.kind}>
        <ResourceKindIcon kind={resource.kind} />
      </span>
      <div className={styles.metadata}>
        <small>
          {resourceKindLabels[resource.kind]} · {resource.courseName}
        </small>
        <h3>
          <a href={openUrl === "#" ? resourceDetailHref(resource) : openUrl}>
            {resource.title}
          </a>
        </h3>
      </div>
      <label className={styles.move}>
        <span>Folder</span>
        <select
          className="themed-select"
          aria-label={`Folder for ${resource.title}`}
          disabled={busy || folders.length === 0}
          value={item.folderId ?? ""}
          onChange={(event) => onMove(item, event.target.value || null)}
        >
          <option value="">Unfiled</option>
          {folders.map(({ id, name }) => (
            <option key={id} value={id}>
              {name}
            </option>
          ))}
        </select>
      </label>
    </li>
  );
}
