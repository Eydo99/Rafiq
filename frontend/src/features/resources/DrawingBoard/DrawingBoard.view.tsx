import { useRef, type CSSProperties } from "react";
import {
  BOARD_WIDTH,
  INK_COLORS,
  PAGE_HEIGHT,
} from "./DrawingBoard.controller";
import { useDrawingBoard } from "./useDrawingBoard";
import styles from "./DrawingBoard.module.css";

interface Props {
  /**
   * Identifies the document this board belongs to. With an id the drawing is
   * saved in this browser and comes back the next time the document opens.
   */
  readonly boardId?: string;
  /** Optional document title used to name exported note files. */
  readonly boardTitle?: string;
}

const saveLabels = {
  saved: "Saved on this device",
  "not-saved": "Couldn’t save on this device",
  "session-only": "Not saved after closing",
} as const;

function Icon({ path }: { readonly path: string }) {
  return (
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
      <path d={path} />
    </svg>
  );
}

/** A freehand notebook for working through a sheet beside the document. */
export function DrawingBoard({ boardId, boardTitle }: Props) {
  const board = useDrawingBoard(boardId, boardTitle);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const { pages } = board.board;

  return (
    <section
      className={styles.board}
      aria-label="Solving board"
      onKeyDown={board.onKeyDown}
    >
      <div className={styles.toolbar} role="toolbar" aria-label="Board tools">
        <div className={styles.group}>
          <button
            type="button"
            aria-pressed={board.tool === "pen"}
            onClick={() => board.setTool("pen")}
          >
            <Icon path="M4 20l4-1 11-11-3-3L5 16z M14 6l3 3" />
            Pen
          </button>
          <button
            type="button"
            aria-pressed={board.tool === "eraser"}
            onClick={() => board.setTool("eraser")}
          >
            <Icon path="M8 20h12 M5 15l9-9 5 5-8 8H8z" />
            Eraser
          </button>
        </div>

        <div className={styles.group} aria-label="Ink colour" role="group">
          {INK_COLORS.map((ink) => (
            <button
              key={ink.id}
              type="button"
              className={styles.swatch}
              style={{ "--swatch": ink.value } as CSSProperties}
              aria-label={ink.label}
              aria-pressed={board.tool === "pen" && board.color === ink.value}
              onClick={() => {
                board.setColor(ink.value);
                board.setTool("pen");
              }}
            />
          ))}
        </div>

        <div className={styles.group}>
          <button
            type="button"
            onClick={board.undo}
            disabled={!board.canUndo}
            aria-label="Undo"
            title="Undo (Ctrl+Z)"
          >
            <Icon path="M9 14L4 9l5-5 M4 9h11a5 5 0 0 1 0 10h-3" />
          </button>
          <button
            type="button"
            onClick={board.redo}
            disabled={!board.canRedo}
            aria-label="Redo"
            title="Redo (Ctrl+Shift+Z)"
          >
            <Icon path="M15 14l5-5-5-5 M20 9H9a5 5 0 0 0 0 10h3" />
          </button>
          <button
            type="button"
            onClick={board.addPage}
            disabled={!board.canAddPage}
          >
            <Icon path="M12 5v14 M5 12h14" />
            Page
          </button>
          <button type="button" onClick={board.clear} disabled={board.isEmpty}>
            Clear
          </button>
        </div>

        <div className={styles.group}>
          <button
            type="button"
            onClick={board.exportNotes}
            disabled={board.isEmpty}
            title="Save a copy to your device"
          >
            <Icon path="M12 3v12 M7 10l5 5 5-5 M5 20h14" />
            Export
          </button>
          <button
            type="button"
            onClick={() => fileInputRef.current?.click()}
            title="Load notes from your device"
          >
            <Icon path="M12 15V3 M7 8l5-5 5 5 M5 20h14" />
            Import
          </button>
          <input
            ref={fileInputRef}
            type="file"
            accept=".json,application/json"
            className={styles.srOnly}
            aria-label="Import notes file"
            onChange={(event) => {
              const file = event.target.files?.[0];
              event.target.value = "";
              if (file) void board.importNotes(file);
            }}
          />
        </div>

        <span className={styles.status}>{saveLabels[board.saveState]}</span>
      </div>

      {board.importError && (
        <div className={styles.errorBanner} role="alert">
          <span>{board.importError}</span>
          <button
            type="button"
            onClick={board.clearImportError}
            aria-label="Dismiss import error"
          >
            Dismiss
          </button>
        </div>
      )}

      <div className={`${styles.body} themed-scrollbar`}>
        <canvas
          ref={board.canvasRef}
          className={styles.canvas}
          style={{ "--pages": pages } as CSSProperties}
          data-tool={board.tool}
          width={Math.round(BOARD_WIDTH * board.scale)}
          height={Math.round(PAGE_HEIGHT * pages * board.scale)}
          tabIndex={-1}
          aria-label={`Drawing surface, ${pages} ${pages === 1 ? "page" : "pages"}. Draw with a mouse, finger or stylus.`}
          {...board.canvasHandlers}
        />
      </div>

      <p className={styles.srOnly} aria-live="polite">
        {board.announcement}
      </p>
    </section>
  );
}
