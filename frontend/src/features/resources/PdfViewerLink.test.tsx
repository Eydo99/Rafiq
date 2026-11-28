import "@testing-library/jest-dom";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { PdfViewerLink } from "./PdfViewerLink";

jest.mock("./PdfViewerModal", () => ({
  PdfViewerModal: ({
    title,
    onClose,
  }: {
    title: string;
    onClose: () => void;
  }) => (
    <div role="dialog" aria-label={title}>
      <button onClick={onClose}>close</button>
    </div>
  ),
}));

function setup(href: string) {
  render(
    <MemoryRouter
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <PdfViewerLink href={href} documentTitle="Week 1">
        Open
      </PdfViewerLink>
    </MemoryRouter>,
  );
}

describe("PdfViewerLink", () => {
  it("opens the viewer for a same-origin PDF", async () => {
    setup("/files/week1.pdf");
    userEvent.click(screen.getByRole("link", { name: "Open" }));
    expect(
      await screen.findByRole("dialog", { name: "Week 1" }),
    ).toBeInTheDocument();
    userEvent.click(screen.getByText("close"));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
  });

  it("leaves other links alone", () => {
    setup("https://example.com/week1.pdf");
    userEvent.click(screen.getByRole("link", { name: "Open" }));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Open" })).toHaveAttribute(
      "href",
      "https://example.com/week1.pdf",
    );
  });
});
