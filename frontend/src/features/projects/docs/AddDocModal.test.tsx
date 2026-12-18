import {
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { AddDocModal } from "./AddDocModal";
import { projectDocsApi } from "./projectDocsApi";

jest.mock("./projectDocsApi", () => ({
  projectDocsApi: { attachLink: jest.fn(), upload: jest.fn() },
}));

test("attaches a link and closes the form on success", async () => {
  const onUploaded = jest.fn();
  jest.mocked(projectDocsApi.attachLink).mockResolvedValue({} as never);
  render(
    <AddDocModal
      projectId="project-1"
      onClose={jest.fn()}
      onUploaded={onUploaded}
    />,
  );
  fireEvent.click(screen.getByRole("button", { name: "Attach link" }));
  fireEvent.change(screen.getByLabelText("Title"), {
    target: { value: "Design" },
  });
  fireEvent.change(screen.getByLabelText("URL"), {
    target: { value: "https://example.com/design" },
  });
  fireEvent.change(screen.getByLabelText("Tag"), {
    target: { value: "DESIGN" },
  });
  const form = screen.getByLabelText("URL").closest("form")!;
  fireEvent.click(within(form).getByRole("button", { name: "Attach link" }));
  await waitFor(() => expect(onUploaded).toHaveBeenCalled());
  expect(projectDocsApi.attachLink).toHaveBeenCalledWith(
    "project-1",
    "Design",
    "https://example.com/design",
    "DESIGN",
  );
});

test("rejects invalid link URLs before submitting", async () => {
  render(
    <AddDocModal
      projectId="project-1"
      onClose={jest.fn()}
      onUploaded={jest.fn()}
    />,
  );
  fireEvent.click(screen.getByRole("button", { name: "Attach link" }));
  fireEvent.change(screen.getByLabelText("Title"), {
    target: { value: "Design" },
  });
  fireEvent.change(screen.getByLabelText("URL"), {
    target: { value: "ftp://example.com" },
  });
  fireEvent.submit(screen.getByLabelText("URL").closest("form")!);
  expect(screen.getByRole("alert").textContent).toContain("HTTP or HTTPS");
  expect(projectDocsApi.attachLink).not.toHaveBeenCalled();
});
