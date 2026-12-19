/// <reference types="jest" />
import "@testing-library/jest-dom";
import { fireEvent, screen } from "@testing-library/react";
import { renderWithRouter as render } from "../../routing/renderWithRouter";
import type { ResourceOverviewResponseDto } from "../../models/interfaces/resources.dto";
import { ResourcesApiService } from "../../services/ResourcesApiService";
import { ResourcesPage } from "./ResourcesPage.view";

const lecture = {
  id: "lecture-1",
  kind: "lecture",
  title: "Linear algebra",
  courseName: "Mathematics",
} as const;

const overview: ResourceOverviewResponseDto = {
  displayName: "Student",
  continuing: [
    {
      resource: lecture,
      position: { kind: "page", current: 4, total: 10 },
      progressPercent: 40,
    },
  ],
  dueSoon: [],
  classActivity: [],
};

beforeEach(() => {
  window.history.replaceState(null, "", "/resources");
});

it("opens Overview by default and renders the three sections from the API", async () => {
  const get = jest.fn().mockResolvedValue(overview);
  render(<ResourcesPage service={new ResourcesApiService({ get })} />);

  expect(
    screen.getByRole("link", { name: "Overview" }).getAttribute("aria-current"),
  ).toBe("page");
  expect(
    await screen.findByRole("heading", { name: "Continue where you left off" }),
  ).toBeTruthy();
  expect(screen.getByRole("heading", { name: "Due soon" })).toBeTruthy();
  expect(
    screen.getByRole("heading", { name: "New from your class" }),
  ).toBeTruthy();
  expect(screen.queryByText(/needs attention/i)).toBeNull();
  expect(
    (
      await screen.findByRole("link", { name: "Resume Linear algebra" })
    ).getAttribute("href"),
  ).toBe("/resources?tab=study-room&resource=lecture-1");
  expect(get).toHaveBeenCalledWith("/resources/overview");
});

it("searches the API and returns to the overview when cleared", async () => {
  const get = jest
    .fn()
    .mockResolvedValueOnce(overview)
    .mockResolvedValueOnce({
      items: [lecture],
      hasMore: false,
    })
    .mockResolvedValueOnce(overview);
  render(<ResourcesPage service={new ResourcesApiService({ get })} />);
  await screen.findByRole("heading", {
    name: /Good (morning|afternoon|evening), Student\.$/,
  });

  fireEvent.change(screen.getByRole("searchbox"), {
    target: { value: "Linear algebra" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Search" }));
  expect(
    await screen.findByRole("link", { name: /Linear algebra/ }),
  ).toBeTruthy();
  expect(get).toHaveBeenCalledWith("/resources/search?q=Linear+algebra");

  fireEvent.click(screen.getByRole("button", { name: "Clear search" }));
  expect(await screen.findByRole("heading", { name: "Due soon" })).toBeTruthy();
});

it("keeps all Overview cards visible if the request fails", async () => {
  const get = jest.fn().mockRejectedValue(new Error("Offline"));
  render(<ResourcesPage service={new ResourcesApiService({ get })} />);

  expect(
    await screen.findByText("No upcoming deadlines to show."),
  ).toBeTruthy();
  expect(screen.getByText("No recent study activity to show.")).toBeTruthy();
  expect(screen.getByText("No class updates to show.")).toBeTruthy();
  expect(screen.queryByRole("alert")).toBeNull();
});

it("shows the caught-up message for an empty deadline list", async () => {
  const get = jest.fn().mockResolvedValue(overview);
  render(<ResourcesPage service={new ResourcesApiService({ get })} />);

  expect(await screen.findByText("You’re all caught up.")).toBeTruthy();
});

it("submits type and course filters without a title query and clears both", async () => {
  const get = jest
    .fn()
    .mockResolvedValueOnce(overview)
    .mockResolvedValueOnce({
      items: [{ id: "math-id", name: "Engineering Mathematics" }],
    })
    .mockResolvedValueOnce({
      items: [],
      hasMore: false,
    })
    .mockResolvedValueOnce(overview);
  render(<ResourcesPage service={new ResourcesApiService({ get })} />);
  await screen.findByRole("heading", {
    name: /Good (morning|afternoon|evening), Student\.$/,
  });

  fireEvent.click(screen.getByText("Filters"));
  await screen.findByRole("option", { name: "Engineering Mathematics" });
  fireEvent.change(screen.getByLabelText("Resource type"), {
    target: { value: "past-paper" },
  });
  fireEvent.change(screen.getByLabelText("Course"), {
    target: { value: "math-id" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Search" }));

  expect(
    await screen.findByText("No resources match your search or filters."),
  ).toBeTruthy();
  expect(get).toHaveBeenCalledWith(
    "/resources/search?kind=past-paper&courseId=math-id",
  );

  fireEvent.click(screen.getByRole("button", { name: "Clear search" }));
  expect(
    (screen.getByLabelText("Resource type") as HTMLSelectElement).value,
  ).toBe("");
  expect((screen.getByLabelText("Course") as HTMLSelectElement).value).toBe("");
  await screen.findByRole("heading", {
    name: /Good (morning|afternoon|evening), Student\.$/,
  });
});

it("keeps search results visible when the search request fails", async () => {
  const get = jest
    .fn()
    .mockResolvedValueOnce(overview)
    .mockRejectedValueOnce(new Error("Offline"));
  render(<ResourcesPage service={new ResourcesApiService({ get })} />);
  await screen.findByRole("heading", {
    name: /Good (morning|afternoon|evening), Student\.$/,
  });

  fireEvent.change(screen.getByRole("searchbox"), {
    target: { value: "Linear algebra" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Search" }));

  expect(
    await screen.findByText("No search results to show right now."),
  ).toBeTruthy();
  expect(screen.getByRole("heading", { name: "Search results" })).toBeTruthy();
  expect(screen.queryByRole("button", { name: "Try again" })).toBeNull();
});

it.each([
  ["/resources", "Resources"],
  ["/resources?tab=sheets", "Sheets & Labs"],
  ["/resources?tab=study-room", "Study Room"],
  ["/resources?tab=saved", "Saved"],
])("dismisses Filters on an outside click at %s", async (path, heading) => {
  window.history.replaceState(null, "", path);
  const get = jest.fn().mockImplementation((endpoint: string) => {
    if (endpoint === "/resources/overview") {
      return Promise.resolve({ ...overview, displayName: null });
    }
    if (endpoint === "/resources/saved") {
      return Promise.resolve({ folders: [], items: [] });
    }
    if (endpoint === "/resources/enrolled-courses") {
      return Promise.resolve({
        items: [{ id: "algorithms", name: "Algorithms" }],
      });
    }
    return Promise.resolve({ items: [] });
  });
  render(<ResourcesPage service={new ResourcesApiService({ get })} />);

  fireEvent.click(screen.getByText("Filters"));
  await screen.findByRole("option", { name: "Algorithms" });
  const filter = screen.getByLabelText("Resource type");
  expect(filter).toBeVisible();
  fireEvent.click(screen.getByRole("heading", { name: heading }));
  expect(filter).not.toBeVisible();
});
