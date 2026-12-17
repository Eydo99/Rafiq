import {
  addPage,
  addStroke,
  BOARD_FILE_VERSION,
  clearBoard,
  commit,
  createHistory,
  EMPTY_BOARD,
  exportFileName,
  loadBoard,
  MAX_PAGES,
  parseBoard,
  parseBoardFile,
  redo,
  saveBoard,
  serializeBoard,
  serializeBoardFile,
  undo,
  type Stroke,
} from "./DrawingBoard.controller";

const stroke: Stroke = {
  tool: "pen",
  color: "#202c38",
  width: 3,
  points: [10, 10, 20, 25],
};

describe("drawing board history", () => {
  it("undoes and redoes strokes", () => {
    let history = createHistory();
    history = commit(history, addStroke(history.present, stroke));
    history = commit(history, addStroke(history.present, stroke));
    expect(history.present.strokes).toHaveLength(2);

    history = undo(history);
    expect(history.present.strokes).toHaveLength(1);
    history = redo(history);
    expect(history.present.strokes).toHaveLength(2);
  });

  it("drops what could be redone once something new is drawn", () => {
    let history = createHistory();
    history = commit(history, addStroke(history.present, stroke));
    history = undo(history);
    history = commit(history, addPage(history.present));
    expect(redo(history)).toBe(history);
  });

  it("can undo clearing the board", () => {
    let history = createHistory({ pages: 2, strokes: [stroke] });
    history = commit(history, clearBoard(history.present));
    expect(history.present).toBe(EMPTY_BOARD);
    history = undo(history);
    expect(history.present).toEqual({ pages: 2, strokes: [stroke] });
  });

  it("ignores undo and redo with nothing to do", () => {
    const history = createHistory();
    expect(undo(history)).toBe(history);
    expect(redo(history)).toBe(history);
  });

  it("stops adding pages at the limit", () => {
    const full = { pages: MAX_PAGES, strokes: [] };
    expect(addPage(full)).toBe(full);
  });
});

describe("saving the board", () => {
  beforeEach(() => window.localStorage.clear());

  it("round-trips through storage", () => {
    const board = { pages: 3, strokes: [stroke] };
    expect(saveBoard(window.localStorage, "k", board)).toBe(true);
    expect(loadBoard(window.localStorage, "k")).toEqual(board);
  });

  it("removes the saved copy when the board is empty", () => {
    saveBoard(window.localStorage, "k", { pages: 1, strokes: [stroke] });
    saveBoard(window.localStorage, "k", EMPTY_BOARD);
    expect(window.localStorage.getItem("k")).toBeNull();
  });

  it("reports when the browser refuses to save", () => {
    const full = {
      setItem: () => {
        throw new Error("QuotaExceededError");
      },
      removeItem: () => undefined,
    } as unknown as Storage;
    expect(saveBoard(full, "k", { pages: 1, strokes: [stroke] })).toBe(false);
  });

  it("starts empty when the saved data is missing or damaged", () => {
    expect(parseBoard(null)).toBe(EMPTY_BOARD);
    expect(parseBoard("not json")).toBe(EMPTY_BOARD);
    expect(
      parseBoard(
        JSON.stringify({
          pages: 999,
          strokes: [
            stroke,
            { tool: "laser", points: [1] },
            { ...stroke, points: [1, 2, 3] },
          ],
        }),
      ),
    ).toEqual({ pages: MAX_PAGES, strokes: [stroke] });
    expect(parseBoard(serializeBoard({ pages: 2, strokes: [] }))).toEqual({
      pages: 2,
      strokes: [],
    });
  });
});

describe("exporting and importing board files", () => {
  it("builds safe filenames from document titles", () => {
    expect(exportFileName("Lecture 3: Calculus!")).toBe(
      "lecture-3-calculus-notes.json",
    );
    expect(exportFileName("   ")).toBe("rafiq-notes.json");
    expect(exportFileName()).toBe("rafiq-notes.json");
  });

  it("round-trips a board through file serialization", () => {
    const board = { pages: 2, strokes: [stroke] };
    const raw = serializeBoardFile(board);
    expect(JSON.parse(raw)).toMatchObject({
      version: BOARD_FILE_VERSION,
      pages: 2,
      strokes: [stroke],
    });
    expect(parseBoardFile(raw)).toEqual({ ok: true, board });
  });

  it("accepts plain board JSON without a version field and clamps pages", () => {
    expect(
      parseBoardFile(JSON.stringify({ pages: 999, strokes: [stroke] })),
    ).toEqual({
      ok: true,
      board: { pages: MAX_PAGES, strokes: [stroke] },
    });
  });

  it("rejects invalid or corrupted note files with a clear error", () => {
    expect(parseBoardFile("not json").ok).toBe(false);
    expect(parseBoardFile("[]").ok).toBe(false);
    expect(
      parseBoardFile(JSON.stringify({ version: 99, pages: 1, strokes: [] })).ok,
    ).toBe(false);
    expect(parseBoardFile(JSON.stringify({ pages: 0, strokes: [] })).ok).toBe(
      false,
    );
    expect(
      parseBoardFile(
        JSON.stringify({ pages: 1, strokes: [{ tool: "laser", points: [1] }] }),
      ).ok,
    ).toBe(false);
  });
});
