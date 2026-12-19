/**
 * Pure drawing-board logic: the board model, undo/redo history, saving to
 * the browser, and painting strokes on a canvas. Kept free of React so it can
 * be unit-tested without a real canvas.
 */

/** Board coordinates are in these units, whatever size the canvas is shown at. */
export const BOARD_WIDTH = 1000;
export const PAGE_HEIGHT = 1400;
export const MAX_PAGES = 20;
const MAX_HISTORY = 100;
const STORAGE_PREFIX = "rafiq.board.v1.";

export type Tool = "pen" | "eraser";

export const INK_COLORS = [
  { id: "ink", label: "Black ink", value: "#202c38" },
  { id: "teal", label: "Teal ink", value: "#0f766e" },
  { id: "brick", label: "Red ink", value: "#b03a2e" },
] as const;

export type InkColor = (typeof INK_COLORS)[number]["value"];

export const PEN_WIDTH = 3;
export const ERASER_WIDTH = 28;

export interface Stroke {
  readonly tool: Tool;
  readonly color: string;
  readonly width: number;
  /** Flat list of x, y pairs in board units: [x0, y0, x1, y1, ...]. */
  readonly points: ReadonlyArray<number>;
}

export interface Board {
  readonly pages: number;
  readonly strokes: ReadonlyArray<Stroke>;
}

export interface History {
  readonly past: ReadonlyArray<Board>;
  readonly present: Board;
  readonly future: ReadonlyArray<Board>;
}

export const EMPTY_BOARD: Board = { pages: 1, strokes: [] };

export function createHistory(board: Board = EMPTY_BOARD): History {
  return { past: [], present: board, future: [] };
}

/** Records a new board state; it can be undone, and clears anything to redo. */
export function commit(history: History, next: Board): History {
  if (next === history.present) return history;
  const past = [...history.past, history.present].slice(-MAX_HISTORY);
  return { past, present: next, future: [] };
}

export function undo(history: History): History {
  if (!history.past.length) return history;
  const previous = history.past[history.past.length - 1];
  return {
    past: history.past.slice(0, -1),
    present: previous,
    future: [history.present, ...history.future],
  };
}

export function redo(history: History): History {
  if (!history.future.length) return history;
  const [next, ...rest] = history.future;
  return {
    past: [...history.past, history.present],
    present: next,
    future: rest,
  };
}

export function addStroke(board: Board, stroke: Stroke): Board {
  return { ...board, strokes: [...board.strokes, stroke] };
}

export function addPage(board: Board): Board {
  if (board.pages >= MAX_PAGES) return board;
  return { ...board, pages: board.pages + 1 };
}

export function clearBoard(board: Board): Board {
  if (!board.strokes.length && board.pages === 1) return board;
  return EMPTY_BOARD;
}

/* ------------------------------------------------------------------ */
/* Saving                                                              */
/* ------------------------------------------------------------------ */

export function storageKeyFor(id: string): string {
  return STORAGE_PREFIX + id;
}

function isStroke(value: unknown): value is Stroke {
  if (!value || typeof value !== "object") return false;
  const s = value as Record<string, unknown>;
  return (
    (s.tool === "pen" || s.tool === "eraser") &&
    typeof s.color === "string" &&
    typeof s.width === "number" &&
    Array.isArray(s.points) &&
    s.points.length >= 2 &&
    s.points.length % 2 === 0 &&
    s.points.every((n) => typeof n === "number" && Number.isFinite(n))
  );
}

/** Reads a saved board; anything missing or damaged gives an empty board. */
export function parseBoard(raw: string | null): Board {
  if (!raw) return EMPTY_BOARD;
  try {
    const data = JSON.parse(raw) as { pages?: unknown; strokes?: unknown };
    const pages =
      typeof data.pages === "number" && Number.isInteger(data.pages)
        ? Math.min(Math.max(data.pages, 1), MAX_PAGES)
        : 1;
    const strokes = Array.isArray(data.strokes)
      ? data.strokes.filter(isStroke)
      : [];
    return { pages, strokes };
  } catch {
    return EMPTY_BOARD;
  }
}

export function serializeBoard(board: Board): string {
  return JSON.stringify(board);
}

export function loadBoard(storage: Storage | undefined, key: string): Board {
  try {
    return parseBoard(storage?.getItem(key) ?? null);
  } catch {
    return EMPTY_BOARD;
  }
}

/** Saves the board; returns false when the browser refuses (storage full, private mode). */
export function saveBoard(
  storage: Storage | undefined,
  key: string,
  board: Board,
): boolean {
  if (!storage) return false;
  try {
    if (board === EMPTY_BOARD || (!board.strokes.length && board.pages === 1)) {
      storage.removeItem(key);
    } else {
      storage.setItem(key, serializeBoard(board));
    }
    return true;
  } catch {
    return false;
  }
}

/* ------------------------------------------------------------------ */
/* Local file export & import                                          */
/* ------------------------------------------------------------------ */

export const BOARD_FILE_VERSION = 1;

export type ImportBoardResult =
  | { readonly ok: true; readonly board: Board }
  | { readonly ok: false; readonly error: string };

/** Builds a safe local filename for an exported board. */
export function exportFileName(title?: string): string {
  const slug = (title ?? "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "");
  return slug ? `${slug}-notes.json` : "rafiq-notes.json";
}

export function serializeBoardFile(board: Board): string {
  return JSON.stringify({
    version: BOARD_FILE_VERSION,
    pages: board.pages,
    strokes: board.strokes,
  });
}

/** Validates and parses a user-imported note file without silently discarding errors. */
export function parseBoardFile(raw: string): ImportBoardResult {
  let parsed: unknown;
  try {
    parsed = JSON.parse(raw);
  } catch {
    return { ok: false, error: "Couldn’t import: file is not valid JSON." };
  }
  if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
    return { ok: false, error: "Couldn’t import: invalid note file." };
  }
  const data = parsed as Record<string, unknown>;
  if (data.version !== undefined && data.version !== BOARD_FILE_VERSION) {
    return {
      ok: false,
      error: "Couldn’t import: unsupported note file version.",
    };
  }
  if (
    typeof data.pages !== "number" ||
    !Number.isInteger(data.pages) ||
    data.pages < 1 ||
    !Array.isArray(data.strokes) ||
    !data.strokes.every(isStroke)
  ) {
    return { ok: false, error: "Couldn’t import: invalid note file." };
  }
  return {
    ok: true,
    board: {
      pages: Math.min(data.pages, MAX_PAGES),
      strokes: data.strokes,
    },
  };
}

/* ------------------------------------------------------------------ */
/* Painting                                                            */
/* ------------------------------------------------------------------ */

/** Rounds to one decimal so saved boards stay small. */
export function roundPoint(value: number): number {
  return Math.round(value * 10) / 10;
}

function prepare(context: CanvasRenderingContext2D, stroke: Stroke) {
  context.globalCompositeOperation =
    stroke.tool === "eraser" ? "destination-out" : "source-over";
  context.strokeStyle = stroke.color;
  context.fillStyle = stroke.color;
  context.lineWidth = stroke.width;
  context.lineCap = "round";
  context.lineJoin = "round";
}

/** Paints the part of a stroke from point index `from` (a pair index) onward. */
export function paintStroke(
  context: CanvasRenderingContext2D,
  stroke: Stroke,
  from = 0,
) {
  const { points } = stroke;
  const count = points.length / 2;
  if (count === 0) return;
  prepare(context, stroke);
  if (count === 1) {
    context.beginPath();
    context.arc(points[0], points[1], stroke.width / 2, 0, Math.PI * 2);
    context.fill();
    return;
  }
  const start = Math.max(from - 1, 0);
  context.beginPath();
  context.moveTo(points[start * 2], points[start * 2 + 1]);
  for (let i = start + 1; i < count; i += 1) {
    context.lineTo(points[i * 2], points[i * 2 + 1]);
  }
  context.stroke();
}

/** Clears the canvas and paints every stroke of the board. */
export function paintBoard(
  context: CanvasRenderingContext2D,
  board: Board,
  scale: number,
) {
  context.setTransform(1, 0, 0, 1, 0, 0);
  context.clearRect(0, 0, context.canvas.width, context.canvas.height);
  context.setTransform(scale, 0, 0, scale, 0, 0);
  for (const stroke of board.strokes) paintStroke(context, stroke);
}
