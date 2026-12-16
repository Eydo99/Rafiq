import "@testing-library/jest-dom";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { PdfViewerModal } from "./PdfViewerModal";

jest.mock("react-pdf", () => ({
  pdfjs: { GlobalWorkerOptions: {} },
  Document: ({ file }: { file: string }) => <div>{file}</div>,
}));
jest.mock("react-pdf/dist/Page/AnnotationLayer.css", () => ({}));
jest.mock("react-pdf/dist/Page/TextLayer.css", () => ({}));

it("shows the drawing board beside the PDF and keeps its canvas when hidden", () => {
  render(
    <PdfViewerModal url="/files/sheet.pdf" title="Sheet" onClose={jest.fn()} />,
  );

  expect(screen.getByText("/files/sheet.pdf")).toBeVisible();
  expect(screen.getByRole("region", { name: "Drawing board" })).toBeVisible();
  const canvas = screen.getByLabelText("Freehand drawing surface");
  userEvent.click(screen.getByRole("button", { name: "Drawing board" }));
  expect(canvas).not.toBeVisible();
  userEvent.click(screen.getByRole("button", { name: "Drawing board" }));
  expect(canvas).toBeVisible();
  expect(screen.getByLabelText("Freehand drawing surface")).toBe(canvas);
});

it("embeds a Drive file alongside the board", () => {
  render(
    <PdfViewerModal
      url="https://drive.google.com/file/d/demo-id/view?resourcekey=key"
      title="Lecture"
      onClose={jest.fn()}
    />,
  );

  expect(screen.getByTitle("Lecture")).toHaveAttribute(
    "src",
    "https://drive.google.com/file/d/demo-id/preview?resourcekey=key",
  );
  expect(screen.getByRole("region", { name: "Drawing board" })).toBeVisible();
  expect(screen.queryByRole("button", { name: "Next page" })).toBeNull();
});
