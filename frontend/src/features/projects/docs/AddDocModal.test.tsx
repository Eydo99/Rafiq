import "@testing-library/jest-dom";
import {
  fireEvent,
  render,
  screen,
  waitFor,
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
  fireEvent.click(screen.getAllByRole("button", { name: "Attach link" })[1]);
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
  fireEvent.click(screen.getAllByRole("button", { name: "Attach link" })[1]);
  expect(screen.getByRole("alert")).toHaveTextContent("HTTP or HTTPS");
  expect(projectDocsApi.attachLink).not.toHaveBeenCalled();
});
