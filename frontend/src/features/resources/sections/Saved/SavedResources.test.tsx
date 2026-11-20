/// <reference types="jest" />
import { fireEvent, render, screen, within } from "@testing-library/react";
import type { SavedResourceDto } from "../../../../models/interfaces/resources.dto";
import { ResourcesApiService } from "../../../../services/ResourcesApiService";
import { ResourcesPage } from "../../ResourcesPage.view";

const lecture: SavedResourceDto = {
  id: "bookmark-lecture",
  resource: {
    id: "lecture-1",
    kind: "lecture",
    title: "Linear algebra lecture",
    courseName: "Mathematics",
  },
  courseId: "math",
  folderId: null,
  openUrl: "/lectures/linear-algebra",
};

const sheet: SavedResourceDto = {
  ...lecture,
  id: "bookmark-sheet",
  resource: {
    ...lecture.resource,
    id: "sheet-1",
    kind: "sheet",
    title: "Linear algebra sheet",
  },
  openUrl: null,
};

beforeEach(() => {
  window.history.replaceState(null, "", "/resources?tab=saved");
});

it("applies title and type filters to saved items only", async () => {
  const get = jest
    .fn()
    .mockImplementation((endpoint: string) =>
      Promise.resolve(
        endpoint === "/resources/saved"
          ? { folders: [], items: [lecture, sheet] }
          : { items: [] },
      ),
    );
  render(<ResourcesPage service={new ResourcesApiService({ get })} />);
  await screen.findByRole("link", { name: "Linear algebra sheet" });

  fireEvent.change(
    screen.getByRole("searchbox", { name: "Search saved resources" }),
    { target: { value: "Linear algebra" } },
  );
  fireEvent.click(screen.getByText("Filters"));
  fireEvent.change(screen.getByLabelText("Resource type"), {
    target: { value: "lecture" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Apply filters" }));

  expect(
    screen
      .getByRole("link", { name: "Linear algebra lecture" })
      .getAttribute("href"),
  ).toBe("/lectures/linear-algebra");
  expect(
    screen.queryByRole("link", { name: "Linear algebra sheet" }),
  ).toBeNull();
  expect(get).toHaveBeenCalledWith("/resources/saved");
  expect(
    get.mock.calls.every(
      ([endpoint]) => !endpoint.startsWith("/resources/search"),
    ),
  ).toBe(true);
});

it("creates a folder, moves a bookmark into it, and browses the folder", async () => {
  const folder = { id: "exam-prep", name: "Exam prep" };
  const get = jest
    .fn()
    .mockResolvedValue({ folders: [], items: [lecture, sheet] });
  const post = jest.fn().mockResolvedValue(folder);
  const patch = jest
    .fn()
    .mockResolvedValue({ ...lecture, folderId: folder.id });
  render(
    <ResourcesPage
      service={new ResourcesApiService({ get }, { post, patch })}
    />,
  );

  fireEvent.click(await screen.findByRole("button", { name: "New folder" }));
  fireEvent.change(screen.getByLabelText("Folder name"), {
    target: { value: " Exam prep " },
  });
  fireEvent.click(screen.getByRole("button", { name: "Create folder" }));
  const folders = screen.getByRole("complementary", { name: "Saved folders" });
  await within(folders).findByRole("button", { name: "Exam prep" });
  expect(post).toHaveBeenCalledWith("/resources/saved/folders", {
    name: "Exam prep",
  });

  fireEvent.change(screen.getByLabelText("Folder for Linear algebra lecture"), {
    target: { value: folder.id },
  });
  await screen.findByText("Linear algebra lecture moved to Exam prep.");
  expect(patch).toHaveBeenCalledWith("/resources/saved/bookmark-lecture", {
    folderId: "exam-prep",
  });

  fireEvent.click(within(folders).getByRole("button", { name: "Exam prep" }));
  expect(
    screen.getByRole("link", { name: "Linear algebra lecture" }),
  ).toBeTruthy();
  expect(
    screen.queryByRole("link", { name: "Linear algebra sheet" }),
  ).toBeNull();
});
