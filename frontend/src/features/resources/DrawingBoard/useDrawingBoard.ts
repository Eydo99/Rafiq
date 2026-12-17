import {
  useCallback,
  useEffect,
  useRef,
  useState,
  type KeyboardEvent,
  type PointerEvent,
} from "react";
import {
  addPage,
  addStroke,
  BOARD_WIDTH,
  clearBoard,
  commit,
  createHistory,
  ERASER_WIDTH,
  exportFileName,
  INK_COLORS,
  loadBoard,
  MAX_PAGES,
  PAGE_HEIGHT,
  paintBoard,
  paintStroke,
  parseBoardFile,
  PEN_WIDTH,
  redo,
  roundPoint,
  saveBoard,
  serializeBoardFile,
  storageKeyFor,
  undo,
  type Stroke,
  type Tool,
} from "./DrawingBoard.controller";

/** The button a pen's eraser end reports (Pointer Events spec). */
const PEN_ERASER_BUTTON = 5;

function browserStorage(): Storage | undefined {
  try {
    return window.localStorage;
  } catch {
    return undefined;
  }
}

function readFileText(file: File): Promise<string> {
  if (typeof file.text === "function") return file.text();
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () =>
      resolve(typeof reader.result === "string" ? reader.result : "");
    reader.onerror = () =>
      reject(reader.error ?? new Error("Could not read file"));
    reader.readAsText(file);
  });
}

interface ActiveStroke {
  readonly pointerId: number;
  readonly tool: Tool;
  readonly color: string;
  readonly width: number;
  readonly points: number[];
}

export type SaveState = "saved" | "not-saved" | "session-only";

export function useDrawingBoard(boardId?: string, boardTitle?: string) {
  const key = boardId ? storageKeyFor(boardId) : null;
  const [history, setHistory] = useState(() =>
    createHistory(key ? loadBoard(browserStorage(), key) : undefined),
  );
  const [tool, setTool] = useState<Tool>("pen");
  const [color, setColor] = useState<string>(INK_COLORS[0].value);
  const [saveState, setSaveState] = useState<SaveState>(
    key ? "saved" : "session-only",
  );
  const [announcement, setAnnouncement] = useState("");
  const [importError, setImportError] = useState<string | null>(null);
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const active = useRef<ActiveStroke | null>(null);
  const sawPen = useRef(false);
  const firstRender = useRef(true);
  const [scale] = useState(() =>
    Math.min(Math.max(window.devicePixelRatio || 1, 1), 2),
  );

  const board = history.present;

  // Repaint whenever the board changes (undo, redo, clear, new page, new stroke).
  useEffect(() => {
    const context = canvasRef.current?.getContext("2d");
    if (context) paintBoard(context, board, scale);
  }, [board, scale]);

  // Save to this browser after every change.
  useEffect(() => {
    if (firstRender.current) {
      firstRender.current = false;
      return;
    }
    if (!key) return;
    setSaveState(
      saveBoard(browserStorage(), key, board) ? "saved" : "not-saved",
    );
  }, [board, key]);

  const toBoardPoint = useCallback(
    (event: { clientX: number; clientY: number }) => {
      const canvas = canvasRef.current;
      if (!canvas) return null;
      const bounds = canvas.getBoundingClientRect();
      if (!bounds.width || !bounds.height) return null;
      const x = ((event.clientX - bounds.left) / bounds.width) * BOARD_WIDTH;
      const y =
        ((event.clientY - bounds.top) / bounds.height) *
        PAGE_HEIGHT *
        board.pages;
      return [roundPoint(x), roundPoint(y)] as const;
    },
    [board.pages],
  );

  function onPointerDown(event: PointerEvent<HTMLCanvasElement>) {
    if (event.pointerType === "pen") sawPen.current = true;
    // Once a stylus has been used, ignore the hand resting on the screen.
    if (event.pointerType === "touch" && sawPen.current) return;
    const penEraser = event.button === PEN_ERASER_BUTTON;
    if ((event.button !== 0 && !penEraser) || active.current) return;
    const point = toBoardPoint(event);
    const context = event.currentTarget.getContext("2d");
    if (!point || !context) return;
    setImportError(null);
    event.preventDefault();
    event.currentTarget.focus({ preventScroll: true });
    event.currentTarget.setPointerCapture?.(event.pointerId);
    const strokeTool: Tool = penEraser ? "eraser" : tool;
    active.current = {
      pointerId: event.pointerId,
      tool: strokeTool,
      color,
      width: strokeTool === "eraser" ? ERASER_WIDTH : PEN_WIDTH,
      points: [point[0], point[1]],
    };
    context.setTransform(scale, 0, 0, scale, 0, 0);
    paintStroke(context, active.current);
  }

  function onPointerMove(event: PointerEvent<HTMLCanvasElement>) {
    const stroke = active.current;
    if (!stroke || stroke.pointerId !== event.pointerId) return;
    const context = event.currentTarget.getContext("2d");
    if (!context) return;
    const native = event.nativeEvent;
    const samples =
      typeof native.getCoalescedEvents === "function"
        ? native.getCoalescedEvents()
        : [];
    const before = stroke.points.length / 2;
    for (const sample of samples.length ? samples : [event]) {
      const point = toBoardPoint(sample);
      if (point) stroke.points.push(point[0], point[1]);
    }
    context.setTransform(scale, 0, 0, scale, 0, 0);
    paintStroke(context, stroke, before);
  }

  function onPointerEnd(event: PointerEvent<HTMLCanvasElement>) {
    const stroke = active.current;
    if (!stroke || stroke.pointerId !== event.pointerId) return;
    active.current = null;
    const finished: Stroke = {
      tool: stroke.tool,
      color: stroke.color,
      width: stroke.width,
      points: stroke.points,
    };
    setHistory((h) => commit(h, addStroke(h.present, finished)));
  }

  function undoLast() {
    if (active.current) return;
    setImportError(null);
    setHistory(undo);
    setAnnouncement("Undid the last change");
  }

  function redoLast() {
    if (active.current) return;
    setImportError(null);
    setHistory(redo);
    setAnnouncement("Redid the change");
  }

  function newPage() {
    setImportError(null);
    setHistory((h) => commit(h, addPage(h.present)));
    setAnnouncement(`Added page ${Math.min(board.pages + 1, MAX_PAGES)}`);
  }

  function clear() {
    setImportError(null);
    setHistory((h) => commit(h, clearBoard(h.present)));
    setAnnouncement("Cleared the board. Undo brings it back.");
  }

  function exportNotes() {
    setImportError(null);
    const filename = exportFileName(boardTitle ?? boardId);
    try {
      const blob = new Blob([serializeBoardFile(board)], {
        type: "application/json",
      });
      const objectUrl = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = objectUrl;
      link.download = filename;
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(objectUrl);
      setAnnouncement(`Exported notes to ${filename}`);
    } catch {
      const message = "Couldn’t export notes to your device.";
      setImportError(message);
      setAnnouncement(message);
    }
  }

  async function importNotes(file: File) {
    setImportError(null);
    try {
      const raw = await readFileText(file);
      const result = parseBoardFile(raw);
      if (!result.ok) {
        setImportError(result.error);
        setAnnouncement(result.error);
        return;
      }
      setHistory((h) => commit(h, result.board));
      setAnnouncement("Imported notes. Undo brings back the previous board.");
    } catch {
      const message = "Couldn’t read the selected file.";
      setImportError(message);
      setAnnouncement(message);
    }
  }

  function onKeyDown(event: KeyboardEvent<HTMLElement>) {
    if (!(event.ctrlKey || event.metaKey) || event.altKey) return;
    const letter = event.key.toLowerCase();
    if (letter === "z" && !event.shiftKey) {
      event.preventDefault();
      event.stopPropagation();
      undoLast();
    } else if ((letter === "z" && event.shiftKey) || letter === "y") {
      event.preventDefault();
      event.stopPropagation();
      redoLast();
    }
  }

  return {
    canvasRef,
    board,
    scale,
    tool,
    setTool,
    color,
    setColor,
    canUndo: history.past.length > 0,
    canRedo: history.future.length > 0,
    canAddPage: board.pages < MAX_PAGES,
    isEmpty: !board.strokes.length && board.pages === 1,
    saveState,
    announcement,
    importError,
    clearImportError: () => setImportError(null),
    undo: undoLast,
    redo: redoLast,
    addPage: newPage,
    clear,
    exportNotes,
    importNotes,
    onKeyDown,
    canvasHandlers: {
      onPointerDown,
      onPointerMove,
      onPointerUp: onPointerEnd,
      onPointerCancel: onPointerEnd,
      onLostPointerCapture: onPointerEnd,
    },
  };
}
