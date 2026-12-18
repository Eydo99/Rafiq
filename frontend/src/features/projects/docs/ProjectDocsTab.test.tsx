import {
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { ProjectDocsTab } from "./ProjectDocsTab";
import { projectDocsApi } from "./projectDocsApi";
import type { ProjectDocSummary } from "./projectDocsApi";

jest.mock("./projectDocsApi", () => ({
  projectDocsApi: { list: jest.fn(), delete: jest.fn(), download: jest.fn() },
}));

const document: ProjectDocSummary = {
  id: "doc-1",
  title: "Report",
  docType: "PDF",
  tag: "REPORT",
  originalFileName: "report.pdf",
  contentType: "application/pdf",
  fileSizeBytes: 10,
  uploadedBy: "user-1",
  uploadedByUsername: "author",
  externalUrl: null,
  createdAt: "2026-12-18T12:00:00Z",
  canDelete: true,
};

beforeEach(() => {
  jest.clearAllMocks();
});

test("shows an Open link for link documents", async () => {
  jest
    .mocked(projectDocsApi.list)
    .mockResolvedValue([
      {
        ...document,
        docType: "LINK",
        externalUrl: "https://example.com/design",
      },
    ]);
  render(<ProjectDocsTab projectId="project-1" />);
  const link = await screen.findByRole("link", { name: "Open" });
  expect(link.getAttribute("href")).toBe("https://example.com/design");
  expect(screen.queryByRole("button", { name: "Download" })).toBeNull();
});

test("confirms deletion and reloads the grid", async () => {
  jest
    .mocked(projectDocsApi.list)
    .mockResolvedValueOnce([
      document,
      { ...document, id: "doc-2", title: "Other", canDelete: false },
    ])
    .mockResolvedValueOnce([]);
  jest.mocked(projectDocsApi.delete).mockResolvedValue(undefined);
  render(<ProjectDocsTab projectId="project-1" />);
  await screen.findByRole("heading", { name: "Report" });
  expect(screen.getAllByRole("button", { name: "Delete" })).toHaveLength(1);
  fireEvent.click(screen.getByRole("button", { name: "Delete" }));
  const dialog = screen.getByRole("dialog");
  expect(projectDocsApi.delete).not.toHaveBeenCalled();
  fireEvent.click(withinDialogDelete(dialog));
  await screen.findByText("No documents found.");
  expect(projectDocsApi.delete).toHaveBeenCalledWith("project-1", "doc-1");
  expect(projectDocsApi.list).toHaveBeenCalledTimes(2);
});

function withinDialogDelete(dialog: HTMLElement) {
  return within(dialog).getByRole("button", { name: "Delete" });
}

test("keeps the confirmation open and shows a deletion error", async () => {
  jest.mocked(projectDocsApi.list).mockResolvedValue([document]);
  jest
    .mocked(projectDocsApi.delete)
    .mockRejectedValue(new Error("Delete failed"));
  render(<ProjectDocsTab projectId="project-1" />);
  await screen.findByRole("heading", { name: "Report" });
  fireEvent.click(screen.getByRole("button", { name: "Delete" }));
  fireEvent.click(withinDialogDelete(screen.getByRole("dialog")));
  await waitFor(() =>
    expect(screen.getByRole("alert").textContent).toBe("Delete failed"),
  );
});
