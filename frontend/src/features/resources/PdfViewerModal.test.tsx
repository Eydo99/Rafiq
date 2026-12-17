import "@testing-library/jest-dom";
import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { PdfViewerModal } from "./PdfViewerModal";
import { storageKeyFor } from "./DrawingBoard/DrawingBoard.controller";

const mockDocumentCalls: Array<Record<string, unknown>> = [];
const mockPageCalls: Array<Record<string, unknown>> = [];

jest.mock("react-pdf", () => {
  const React = require("react");
  return {
    pdfjs: { GlobalWorkerOptions: {} },
    Document: (props: Record<string, unknown>) => {
      mockDocumentCalls.push(props);
      React.useEffect(() => {
        if (
          props.file === "/multi/slides.pdf" &&
          typeof props.onLoadSuccess === "function"
        ) {
          props.onLoadSuccess({
            numPages: 5,
            getPage: async () => ({
              getViewport: () => ({ width: 1600, height: 900 }),
            }),
          });
        }
      }, [props.file, props.onLoadSuccess]);
      return React.createElement(
        "div",
        null,
        `PDF ${String(props.file)}`,
        props.children,
      );
    },
    Page: (props: Record<string, unknown>) => {
      mockPageCalls.push(props);
      React.useEffect(() => {
        if (typeof props.onLoadSuccess !== "function") return;
        if (props.pageNumber === 4) {
          props.onLoadSuccess({ originalWidth: 800, originalHeight: 1200 });
        } else {
          props.onLoadSuccess({ originalWidth: 1600, originalHeight: 900 });
        }
      }, [props.pageNumber, props.onLoadSuccess]);
      return React.createElement("div", {
        "data-testid": `page-${String(props.pageNumber)}`,
      });
    },
  };
});
jest.mock("react-pdf/dist/Page/AnnotationLayer.css", () => ({}));
jest.mock("react-pdf/dist/Page/TextLayer.css", () => ({}));

beforeAll(() => {
  // jsdom has no canvas; the board copes with a missing drawing context.
  jest
    .spyOn(HTMLCanvasElement.prototype, "getContext")
    .mockImplementation(() => null);
});

beforeEach(() => {
  window.localStorage.clear();
  mockDocumentCalls.length = 0;
  mockPageCalls.length = 0;
  delete (globalThis as { IntersectionObserver?: unknown }).IntersectionObserver;
});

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

it("disables react-pdf suspense so loading pages never hide the viewer", () => {
  render(
    <PdfViewerModal
      url="/files/sheet.pdf"
      title="Sheet"
      onClose={jest.fn()}
    />,
  );

  expect(mockDocumentCalls[0]?.suspense).toBe(false);
});

it("uses one shared IntersectionObserver and keeps page aspect changes local to that slot", async () => {
  const observed: Element[] = [];
  let observerCount = 0;
  let observerCallback:
    | ((entries: Array<{ target: Element; isIntersecting: boolean }>) => void)
    | null = null;

  (globalThis as { IntersectionObserver?: unknown }).IntersectionObserver =
    class {
      constructor(
        cb: (
          entries: Array<{ target: Element; isIntersecting: boolean }>,
        ) => void,
      ) {
        observerCount += 1;
        observerCallback = cb;
      }
      observe(el: Element) {
        observed.push(el);
      }
      unobserve() {}
      disconnect() {}
    };

  const { unmount } = render(
    <PdfViewerModal
      url="/multi/slides.pdf"
      title="Slides"
      onClose={jest.fn()}
    />,
  );

  await waitFor(() => {
    expect(screen.getByTestId("page-1")).toBeInTheDocument();
  });

  // One observer serves all 5 slots instead of creating one per page.
  expect(observerCount).toBe(1);
  expect(observed).toHaveLength(5);

  // Pages 1 and 2 mount initially; far pages wait until they enter view.
  expect(screen.getByTestId("page-2")).toBeInTheDocument();
  expect(screen.queryByTestId("page-4")).toBeNull();
  expect(
    mockPageCalls.every((p) => p.loading === null && p.error === null),
  ).toBe(true);

  // Page 1 calibrated all slots to 16:9 (900 / 1600 = 0.5625) before pages loaded.
  const slot1 = document.querySelector('[data-page="1"]') as HTMLElement;
  const slot4 = document.querySelector('[data-page="4"]') as HTMLElement;
  const initialSlot1Height = slot1.style.minHeight;
  expect(slot4.style.minHeight).toBe(initialSlot1Height);

  // Scroll page 4 (portrait 800x1200) into view; only slot 4's height changes.
  act(() => {
    observerCallback?.([{ target: slot4, isIntersecting: true }]);
  });

  await waitFor(() => {
    expect(screen.getByTestId("page-4")).toBeInTheDocument();
  });
  expect(slot4.style.minHeight).not.toBe(initialSlot1Height);
  expect(slot1.style.minHeight).toBe(initialSlot1Height);
  unmount();
});
