import { canPreviewInApp, isPdfUrl, isSameOrigin } from "./pdfUrl";

describe("pdfUrl", () => {
  it("detects PDFs by path, ignoring query and hash", () => {
    expect(isPdfUrl("/files/week1.pdf")).toBe(true);
    expect(isPdfUrl("/files/WEEK1.PDF?download=1#page=2")).toBe(true);
    expect(isPdfUrl("/files/week1.docx")).toBe(false);
    expect(isPdfUrl("https://example.com/viewer?file=a.pdf")).toBe(false);
  });

  it("detects same-origin URLs", () => {
    expect(isSameOrigin("/files/a.pdf")).toBe(true);
    expect(isSameOrigin(`${window.location.origin}/a.pdf`)).toBe(true);
    expect(isSameOrigin("https://other.example/a.pdf")).toBe(false);
  });

  it("previews same-origin PDFs and Google Drive file links", () => {
    expect(canPreviewInApp("/files/a.pdf")).toBe(true);
    expect(canPreviewInApp("https://other.example/a.pdf")).toBe(false);
    expect(canPreviewInApp("/files/a.png")).toBe(false);
    expect(
      canPreviewInApp("https://drive.google.com/file/d/demo-id/view"),
    ).toBe(true);
    expect(
      canPreviewInApp("https://drive.google.com.example/file/d/demo-id/view"),
    ).toBe(false);
  });
});
