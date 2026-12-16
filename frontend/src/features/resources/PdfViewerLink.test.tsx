import "@testing-library/jest-dom";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { PdfViewerLink } from "./PdfViewerLink";

jest.mock("./PdfViewerModal", () => ({
  PdfViewerModal: ({
    title,
    url,
    openHref,
    onClose,
    startWithBoard,
    boardId,
  }: {
    title: string;
    url: string;
    openHref?: string;
    onClose: () => void;
    startWithBoard?: boolean;
    boardId?: string;
  }) => (
    <div
      role="dialog"
      aria-label={title}
      data-url={url}
      data-open-href={openHref}
      data-board={String(Boolean(startWithBoard))}
      data-board-id={boardId}
    >
      <button onClick={onClose}>close</button>
    </div>
  ),
}));

function setup(href: string, resourceId?: string, solve?: boolean) {
  render(
    <MemoryRouter
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <PdfViewerLink
        href={href}
        documentTitle="Week 1"
        resourceId={resourceId}
        solve={solve}
      >
        Open
      </PdfViewerLink>
    </MemoryRouter>,
  );
}

describe("PdfViewerLink", () => {
  it("opens the viewer for a same-origin PDF", async () => {
    setup("/files/week1.pdf");
    userEvent.click(screen.getByRole("link", { name: "Open" }));
    const dialog = await screen.findByRole("dialog", { name: "Week 1" });
    expect(dialog).toHaveAttribute("data-url", "/files/week1.pdf");
    userEvent.click(screen.getByText("close"));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
  });

  it("loads Google Drive links through the backend endpoint", async () => {
    const drive = "https://drive.google.com/file/d/abc123/view";
    setup(drive, "res-1");
    userEvent.click(screen.getByRole("link", { name: "Open" }));
    const dialog = await screen.findByRole("dialog", { name: "Week 1" });
    expect(dialog).toHaveAttribute("data-url", "/api/v1/resources/res-1/file");
    expect(dialog).toHaveAttribute("data-open-href", drive);
  });

  it("opens a Google Slides lecture in the viewer without the board", async () => {
    const slides = "https://docs.google.com/presentation/d/abc123XYZ_/edit";
    setup(slides, "lec-7");
    userEvent.click(screen.getByRole("link", { name: "Open" }));
    const dialog = await screen.findByRole("dialog", { name: "Week 1" });
    expect(dialog).toHaveAttribute("data-url", "/api/v1/resources/lec-7/file");
    expect(dialog).toHaveAttribute("data-board", "false");
    expect(dialog).toHaveAttribute("data-board-id", "lec-7");
  });

  it("opens sheets with the solving board", async () => {
    setup("https://drive.google.com/file/d/abc123/view", "sheet-1", true);
    userEvent.click(screen.getByRole("link", { name: "Open" }));
    const dialog = await screen.findByRole("dialog", { name: "Week 1" });
    expect(dialog).toHaveAttribute("data-board", "true");
  });

  it("leaves Google links alone when there is no resource id", () => {
    setup("https://drive.google.com/file/d/abc123/view");
    userEvent.click(screen.getByRole("link", { name: "Open" }));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
  });

  it("leaves other links alone", () => {
    setup("https://example.com/week1.pdf", "res-2");
    userEvent.click(screen.getByRole("link", { name: "Open" }));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Open" })).toHaveAttribute(
      "href",
      "https://example.com/week1.pdf",
    );
  });
});
