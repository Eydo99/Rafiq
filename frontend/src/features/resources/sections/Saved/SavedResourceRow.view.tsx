import { sanitizeHref } from "../../../../config/security.util";
import type { SavedResourceDto } from "../../../../models/interfaces/resources.dto";
import { PdfViewerLink } from "../../PdfViewerLink";
import { isSolvable, resourceDetailHref } from "../../resourceNavigation";
import { resourceKindLabels } from "../../ResourceTypeSelect";
import { ResourceKindIcon } from "./ResourceKindIcon";
import styles from "./SavedResources.module.css";

interface Props {
  readonly item: SavedResourceDto;
  readonly movable: boolean;
  readonly picked: boolean;
  readonly onPick: () => void;
  readonly onDragStart: () => void;
  readonly onDragEnd: () => void;
}

export function SavedResourceRow({
  item,
  movable,
  picked,
  onPick,
  onDragStart,
  onDragEnd,
}: Props) {
  const { resource } = item;
  const openUrl = item.openUrl ? sanitizeHref(item.openUrl) : "#";

  return (
    <li
      className={styles.row}
      draggable={movable}
      data-picked={picked}
      onDragStart={(event) => {
        if (!movable) {
          event.preventDefault();
          return;
        }
        event.dataTransfer.setData("text/plain", item.id);
        event.dataTransfer.effectAllowed = "move";
        onDragStart();
      }}
      onDragEnd={onDragEnd}
    >
      <button
        className={styles.grip}
        type="button"
        aria-label={`Move ${resource.title}`}
        aria-pressed={picked}
        disabled={!movable}
        onClick={onPick}
      >
        <span aria-hidden="true">⠿</span>
      </button>
      <span className={styles.kindIcon} data-kind={resource.kind}>
        <ResourceKindIcon kind={resource.kind} />
      </span>
      <div className={styles.metadata}>
        <small>
          {resourceKindLabels[resource.kind]} · {resource.courseName}
        </small>
        <h3>
          <PdfViewerLink
            href={openUrl === "#" ? resourceDetailHref(resource) : openUrl}
            documentTitle={resource.title}
            resourceId={resource.id}
            solve={isSolvable(resource.kind)}
            draggable={false}
          >
            {resource.title}
          </PdfViewerLink>
        </h3>
      </div>
    </li>
  );
}
