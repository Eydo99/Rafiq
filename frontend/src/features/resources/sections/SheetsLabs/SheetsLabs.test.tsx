/// <reference types="jest" />
import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { renderWithRouter as render } from "../../../../routing/renderWithRouter";
import { ResourcesApiService } from "../../../../services/ResourcesApiService";
import { ResourcesPage } from "../../ResourcesPage.view";

it("lists assignment links and dates and scopes submission filters to Sheets & Labs", async () => {
  window.history.replaceState(null, "", "/resources?tab=sheets");
  const dueAt = "2026-11-25T16:00:00Z";
  const submittedAt = "2026-11-24T18:00:00Z";
  const sheet = {
    id: "sheet-1",
    kind: "sheet",
    title: "Graph algorithms",
    courseName: "Algorithms",
    dueAt,
    resourceUrl: "/files/graphs.pdf",
    submissionUrl: "/submit/graphs",
    submissionStatus: "submitted",
    submittedAt,
  };
  const get = jest.fn().mockImplementation((path: string) => {
    if (path === "/resources/sheets-labs")
      return Promise.resolve({ items: [sheet] });
    if (path === "/resources/enrolled-courses")
      return Promise.resolve({ items: [] });
    if (
      path === "/resources/sheets-labs?q=Graph&submissionStatus=unsubmitted"
    ) {
      return Promise.resolve({ items: [] });
    }
    return Promise.reject(new Error("Unexpected request"));
  });
  render(<ResourcesPage service={new ResourcesApiService({ get })} />);

  expect(
    await screen.findByRole("heading", { name: "Graph algorithms" }),
  ).toBeTruthy();
  const row = within(screen.getByRole("listitem"));
  expect(row.getByText("Submitted")).toBeTruthy();
  expect(row.getByText("Submitted on")).toBeTruthy();
  expect(row.getByText("Due")).toBeTruthy();
  expect(
    row
      .getAllByRole("time")
      .every((date) => date.textContent?.includes("2026")),
  ).toBe(true);
  expect(
    row.getAllByRole("time").map((date) => date.getAttribute("datetime")),
  ).toEqual([dueAt, submittedAt]);
  expect(screen.getByRole("link", { name: "Open" }).getAttribute("href")).toBe(
    "/files/graphs.pdf",
  );
  expect(
    screen.getByRole("link", { name: "Submit" }).getAttribute("href"),
  ).toBe("/submit/graphs");

  fireEvent.click(screen.getByText("Filters"));
  await waitFor(() =>
    expect(get).toHaveBeenCalledWith("/resources/enrolled-courses"),
  );
  fireEvent.change(
    screen.getByRole("searchbox", { name: "Search sheets and labs" }),
    { target: { value: "Graph" } },
  );
  fireEvent.change(screen.getByLabelText("Submission status"), {
    target: { value: "unsubmitted" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Apply filters" }));

  expect(
    await screen.findByText("No sheets or labs match your search and filters."),
  ).toBeTruthy();
  expect(get).toHaveBeenCalledWith(
    "/resources/sheets-labs?q=Graph&submissionStatus=unsubmitted",
  );
});

it.each([
  ["an empty response", false, "You’re all caught up."],
  ["a failed request", true, "No sheets or labs to show right now."],
])(
  "keeps the Sheets & Labs list visible after %s",
  async (_, fails, message) => {
    window.history.replaceState(null, "", "/resources?tab=sheets");
    const get = fails
      ? jest.fn().mockRejectedValue(new Error("Offline"))
      : jest.fn().mockResolvedValue({ items: [] });
    render(<ResourcesPage service={new ResourcesApiService({ get })} />);

    expect(screen.getByRole("heading", { name: "Sheets & Labs" })).toBeTruthy();
    expect(await screen.findByText(message)).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Try again" })).toBeNull();
  },
);

it("shows a custom submission link label and a disabled TBD button for missing links", async () => {
  window.history.replaceState(null, "", "/resources?tab=sheets");
  const assignment = {
    kind: "lab",
    title: "Concurrency lab",
    courseName: "Operating Systems",
    resourceUrl: null,
    dueAt: null,
    submittedAt: null,
    submissionStatus: "unsubmitted",
  };
  const get = jest.fn().mockResolvedValue({
    items: [
      {
        ...assignment,
        id: "lab-1",
        submissionUrl: "/submit/lab",
        submissionLabel: "MS Teams",
      },
      { ...assignment, id: "lab-2", submissionUrl: null },
    ],
  });
  render(<ResourcesPage service={new ResourcesApiService({ get })} />);

  expect(
    (await screen.findByRole("link", { name: "MS Teams" })).getAttribute(
      "href",
    ),
  ).toBe("/submit/lab");
  expect(
    (screen.getByRole("button", { name: "TBD" }) as HTMLButtonElement).disabled,
  ).toBe(true);
});
