import "@testing-library/jest-dom";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import {
  serializeBoardFile,
  storageKeyFor,
  type Stroke,
} from "./DrawingBoard.controller";
import { DrawingBoard } from "./DrawingBoard.view";

const sampleStroke: Stroke = {
  tool: "pen",
  color: "#202c38",
  width: 3,
  points: [10, 10, 25, 30],
};

beforeAll(() => {
  jest
    .spyOn(HTMLCanvasElement.prototype, "getContext")
    .mockImplementation(() => null);
});

beforeEach(() => {
  window.localStorage.clear();
});

afterEach(() => {
  jest.restoreAllMocks();
  jest
    .spyOn(HTMLCanvasElement.prototype, "getContext")
    .mockImplementation(() => null);
});

describe("DrawingBoard export and import", () => {
  it("disables Export when the board is empty and exports a local JSON file once content exists", () => {
    const createObjectURL = jest.fn(() => "blob:notes-url");
    const revokeObjectURL = jest.fn();
    Object.defineProperty(URL, "createObjectURL", {
      writable: true,
      value: createObjectURL,
    });
    Object.defineProperty(URL, "revokeObjectURL", {
      writable: true,
      value: revokeObjectURL,
    });
    const clickSpy = jest
      .spyOn(HTMLAnchorElement.prototype, "click")
      .mockImplementation(() => undefined);

    render(<DrawingBoard boardId="sheet-2" boardTitle="Sheet 2" />);

    const exportBtn = screen.getByRole("button", { name: /export/i });
    expect(exportBtn).toBeDisabled();

    userEvent.click(screen.getByRole("button", { name: "Page" }));
    expect(exportBtn).toBeEnabled();

    userEvent.click(exportBtn);

    expect(createObjectURL).toHaveBeenCalledTimes(1);
    expect(clickSpy).toHaveBeenCalledTimes(1);
    expect(revokeObjectURL).toHaveBeenCalledWith("blob:notes-url");
  });

  it("imports a valid note file, persists it locally, and supports undo", async () => {
    render(<DrawingBoard boardId="sheet-5" boardTitle="Sheet 5" />);

    const imported = { pages: 3, strokes: [sampleStroke] };
    const file = new File(
      [serializeBoardFile(imported)],
      "sheet-5-notes.json",
      {
        type: "application/json",
      },
    );
    const input = screen.getByLabelText("Import notes file");

    fireEvent.change(input, { target: { files: [file] } });

    await waitFor(() => {
      expect(screen.getByLabelText(/drawing surface, 3 pages/i)).toBeVisible();
    });
    expect(
      JSON.parse(window.localStorage.getItem(storageKeyFor("sheet-5")) ?? "{}"),
    ).toEqual(imported);

    userEvent.click(screen.getByRole("button", { name: "Undo" }));
    expect(screen.getByLabelText(/drawing surface, 1 page\./i)).toBeVisible();
  });

  it("shows an error without overwriting notes when an invalid file is imported", async () => {
    window.localStorage.setItem(
      storageKeyFor("sheet-6"),
      JSON.stringify({ pages: 2, strokes: [sampleStroke] }),
    );
    render(<DrawingBoard boardId="sheet-6" boardTitle="Sheet 6" />);

    const badFile = new File(["{not valid"], "broken.json", {
      type: "application/json",
    });
    const input = screen.getByLabelText("Import notes file");

    fireEvent.change(input, { target: { files: [badFile] } });

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent(/not valid json/i);
    expect(screen.getByLabelText(/drawing surface, 2 pages/i)).toBeVisible();

    userEvent.click(
      screen.getByRole("button", { name: /dismiss import error/i }),
    );
    expect(screen.queryByRole("alert")).toBeNull();
  });
});
