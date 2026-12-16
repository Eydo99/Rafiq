import "@testing-library/jest-dom";
import { fireEvent, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { PdfViewerModal } from "./PdfViewerModal";
import { storageKeyFor } from "./DrawingBoard/DrawingBoard.controller";

jest.mock("react-pdf", () => ({
  pdfjs: { GlobalWorkerOptions: {} },
  Document: ({ file }: { file: string }) => <div>PDF {file}</div>,
  Page: () => null,
}));
jest.mock("react-pdf/dist/Page/AnnotationLayer.css", () => ({}));
jest.mock("react-pdf/dist/Page/TextLayer.css", () => ({}));

beforeAll(() => {
  // jsdom has no canvas; the board copes with a missing drawing context.
  jest
    .spyOn(HTMLCanvasElement.prototype, "getContext")
    .mockImplementation(() => null);
});

beforeEach(() => window.localStorage.clear());

const solveToggle = () => screen.getByRole("button", { name: /solve beside/i });

it("opens a lecture without the board and shows it on request", () => {
  render(
    <PdfViewerModal
      url="/api/v1/resources/lec-1/file"
      title="Lecture 3"
      onClose={jest.fn()}
    />,
  );

  expect(screen.getByText("PDF /api/v1/resources/lec-1/file")).toBeVisible();
  expect(solveToggle()).toHaveAttribute("aria-pressed", "false");
  expect(screen.queryByRole("region", { name: "Solving board" })).toBeNull();

  userEvent.click(solveToggle());
  expect(solveToggle()).toHaveAttribute("aria-pressed", "true");
  expect(screen.getByRole("region", { name: "Solving board" })).toBeVisible();
  expect(screen.getByRole("separator")).toBeVisible();
});

it("opens a sheet beside the board and keeps the board when it is hidden", () => {
  render(
    <PdfViewerModal
      url="/api/v1/resources/sheet-1/file"
      title="Sheet 2"
      onClose={jest.fn()}
      startWithBoard
      boardId="sheet-1"
    />,
  );

  const canvas = screen.getByLabelText(/drawing surface/i);
  expect(canvas).toBeVisible();

  userEvent.click(solveToggle());
  expect(canvas).not.toBeVisible();
  userEvent.click(solveToggle());
  expect(screen.getByLabelText(/drawing surface/i)).toBe(canvas);
});

it("resizes the split from the keyboard", () => {
  render(
    <PdfViewerModal
      url="/files/sheet.pdf"
      title="Sheet"
      onClose={jest.fn()}
      startWithBoard
    />,
  );

  const divider = screen.getByRole("separator", {
    name: "Resize document and board",
  });
  expect(divider).toHaveAttribute("aria-valuenow", "50");
  fireEvent.keyDown(divider, { key: "ArrowRight" });
  expect(divider).toHaveAttribute("aria-valuenow", "55");
  fireEvent.keyDown(divider, { key: "End" });
  expect(divider).toHaveAttribute("aria-valuenow", "75");
  fireEvent.keyDown(divider, { key: "ArrowRight" });
  expect(divider).toHaveAttribute("aria-valuenow", "75");
  fireEvent.keyDown(divider, { key: "Home" });
  expect(divider).toHaveAttribute("aria-valuenow", "25");
});

it("brings back a saved drawing for the same document", () => {
  window.localStorage.setItem(
    storageKeyFor("sheet-9"),
    JSON.stringify({ pages: 3, strokes: [] }),
  );
  render(
    <PdfViewerModal
      url="/files/sheet.pdf"
      title="Sheet"
      onClose={jest.fn()}
      startWithBoard
      boardId="sheet-9"
    />,
  );

  expect(screen.getByLabelText(/drawing surface, 3 pages/i)).toBeVisible();
  userEvent.click(screen.getByRole("button", { name: "Page" }));
  expect(screen.getByLabelText(/drawing surface, 4 pages/i)).toBeVisible();
  expect(
    JSON.parse(window.localStorage.getItem(storageKeyFor("sheet-9")) ?? "{}"),
  ).toEqual({ pages: 4, strokes: [] });

  userEvent.click(screen.getByRole("button", { name: "Undo" }));
  expect(screen.getByLabelText(/drawing surface, 3 pages/i)).toBeVisible();
});

it("closes on Escape from the board", () => {
  const onClose = jest.fn();
  render(
    <PdfViewerModal
      url="/files/sheet.pdf"
      title="Sheet"
      onClose={onClose}
      startWithBoard
    />,
  );
  fireEvent.keyDown(screen.getByRole("button", { name: "Pen" }), {
    key: "Escape",
  });
  expect(onClose).toHaveBeenCalled();
});
