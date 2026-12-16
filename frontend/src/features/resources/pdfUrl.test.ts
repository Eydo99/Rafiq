import {
  canPreviewInApp,
  isGoogleFileUrl,
  isPdfUrl,
  isSameOrigin,
  resolvePreviewUrl,
  resourceFileUrl,
} from "./pdfUrl";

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

  it("previews same-origin PDFs and resolves Drive files through the backend", () => {
    expect(canPreviewInApp("/files/a.pdf")).toBe(true);
    expect(canPreviewInApp("https://other.example/a.pdf")).toBe(false);
    expect(canPreviewInApp("/files/a.png")).toBe(false);
    expect(canPreviewInApp("https://drive.google.com/file/d/demo-id/view")).toBe(false);
    expect(
      canPreviewInApp("https://drive.google.com.example/file/d/demo-id/view"),
    ).toBe(false);
  });

  it("recognises Google Drive and Docs links", () => {
    expect(isGoogleFileUrl("https://drive.google.com/file/d/abc/view")).toBe(
      true,
    );
    expect(isGoogleFileUrl("https://docs.google.com/document/d/abc/edit")).toBe(
      true,
    );
    expect(isGoogleFileUrl("http://drive.google.com/file/d/abc")).toBe(false);
    expect(isGoogleFileUrl("https://evil.example/drive.google.com")).toBe(
      false,
    );
    expect(isGoogleFileUrl("not a url")).toBe(false);
  });

  it("builds the backend file URL from the API base", () => {
    expect(resourceFileUrl("11111111-2222")).toBe(
      "/api/v1/resources/11111111-2222/file",
    );
  });

  it("chooses what the viewer should load", () => {
    const drive = "https://drive.google.com/file/d/abc/view";
    expect(resolvePreviewUrl("/files/a.pdf", "id1")).toBe("/files/a.pdf");
    expect(resolvePreviewUrl(drive, "id1")).toBe("/api/v1/resources/id1/file");
    expect(resolvePreviewUrl(drive)).toBeNull();
    expect(resolvePreviewUrl("https://example.com/a.pdf", "id1")).toBeNull();
  });
});
