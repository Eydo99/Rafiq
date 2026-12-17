/// <reference types="jest" />
import "@testing-library/jest-dom";
import { fireEvent, screen, waitFor } from "@testing-library/react";
import type { ResourceOverviewResponseDto } from "../../../../models/interfaces/resources.dto";
import { renderWithRouter as render } from "../../../../routing/renderWithRouter";
import type { IHttpClient, IHttpWriter } from "../../../../services/HttpClient";
import { ResourcesApiService } from "../../../../services/ResourcesApiService";
import { ResourcesRoute } from "../../ResourcesRoute";

const sampleOverview: ResourceOverviewResponseDto = {
  displayName: "Youssef",
  scope: "class",
  courseId: null,
  canModerateHelp: true,
  lastClassUpdateAt: new Date(Date.now() - 10 * 60_000).toISOString(),
  continuing: [
    {
      resource: {
        id: "sheet-4",
        kind: "sheet",
        title: "Sheet 4 · IP addressing & subnetting",
        courseName: "Computer Networks",
      },
      position: { kind: "problem", current: 3, total: 10 },
      progressPercent: 30,
    },
    {
      resource: {
        id: "lec-8",
        kind: "lecture",
        title: "Lecture 8 · Second-order differential equations",
        courseName: "Mathematics II",
      },
      position: { kind: "page", current: 14, total: 20 },
      progressPercent: 70,
    },
  ],
  dueSoon: [
    {
      resource: {
        id: "sheet-2",
        kind: "sheet",
        title: "Sheet 2",
        courseName: "Mathematics II",
      },
      dueAt: "2026-12-10T23:59:00Z",
      overdue: true,
    },
    {
      resource: {
        id: "sheet-4",
        kind: "sheet",
        title: "Sheet 4",
        courseName: "Computer Networks",
      },
      dueAt: "2026-12-20T23:59:00Z",
      overdue: false,
    },
  ],
  courses: [
    {
      id: "course-net",
      code: "CSE 331",
      name: "Computer Networks",
      lecturesOpened: 2,
      lecturesTotal: 3,
      sheetsLabsToDo: 4,
      nextDue: {
        resourceId: "sheet-4",
        title: "Sheet 4",
        dueAt: "2026-12-20T12:00:00Z",
      },
    },
    {
      id: "course-math",
      code: "MATH 204",
      name: "Mathematics II",
      lecturesOpened: 0,
      lecturesTotal: 2,
      sheetsLabsToDo: 1,
      nextDue: null,
    },
  ],
  classUpdates: [
    {
      id: "sheet-4:new",
      resource: {
        id: "sheet-4",
        kind: "sheet",
        title: "Sheet 4 · IP addressing & subnetting",
        courseName: "Computer Networks",
      },
      change: "new",
      occurredAt: "2026-12-17T01:00:00Z",
    },
  ],
  classActivity: [],
  classmateHelp: [
    {
      id: "help-1",
      resourceId: "sheet-4",
      resourceKind: "sheet",
      resourceTitle: "Sheet 4",
      courseId: "course-net",
      courseName: "Computer Networks",
      authorName: "Mariam Adel",
      authoredByViewer: false,
      title: "Subnet masks, step by step",
      category: "explanation",
      body: "Convert CIDR /n to binary mask and compute block size.",
      resourceUrl: "https://example.com/cidr",
      status: "approved",
      helpfulCount: 12,
      viewerHelped: false,
      dueAt: "2026-12-20T23:59:00Z",
      createdAt: "2026-12-16T12:00:00Z",
    },
  ],
  pendingClassmateHelp: [
    {
      id: "help-pending-1",
      resourceId: "sheet-4",
      resourceKind: "sheet",
      resourceTitle: "Sheet 4",
      courseId: "course-net",
      courseName: "Computer Networks",
      authorName: "Omar Hassan",
      authoredByViewer: false,
      title: "Common CIDR off-by-one mistake",
      category: "common-mistakes",
      body: "Remember to subtract network and broadcast addresses.",
      resourceUrl: null,
      status: "pending",
      helpfulCount: 0,
      viewerHelped: false,
      dueAt: "2026-12-20T23:59:00Z",
      createdAt: "2026-12-16T14:00:00Z",
    },
  ],
};

function createWriter(overrides?: Partial<IHttpWriter>): IHttpWriter {
  return {
    post: jest.fn(),
    put: jest.fn(),
    patch: jest.fn(),
    delete: jest.fn(),
    ...overrides,
  };
}

beforeEach(() => {
  window.history.replaceState(null, "", "/resources");
});

it("renders all five Overview sections, overdue pill, course counts, and no 'Needs attention'", async () => {
  const http: IHttpClient = {
    get: jest.fn().mockResolvedValue(sampleOverview),
  };
  const { ResourcesPage } = await import("../../ResourcesPage.view");
  render(
    <ResourcesPage service={new ResourcesApiService(http, createWriter())} />,
  );

  expect(
    await screen.findByRole("heading", {
      name: /Good (morning|afternoon|evening), Youssef\.$/,
    }),
  ).toBeInTheDocument();
  expect(
    screen.getByText("Pick one thing. Start with five minutes."),
  ).toBeInTheDocument();
  expect(
    screen.getByText("Your notes and solutions are private"),
  ).toBeInTheDocument();

  expect(
    screen.getByRole("heading", { name: "Continue where you left off" }),
  ).toBeInTheDocument();
  expect(screen.getByRole("heading", { name: "Due soon" })).toBeInTheDocument();
  expect(
    screen.getByRole("heading", { name: "Your courses" }),
  ).toBeInTheDocument();
  expect(
    screen.getByRole("heading", { name: "New from your class" }),
  ).toBeInTheDocument();
  expect(
    screen.getByRole("heading", { name: "From your classmates" }),
  ).toBeInTheDocument();
  expect(screen.queryByText(/needs attention/i)).toBeNull();

  // Overdue badge & course stats
  expect(screen.getByText("Overdue")).toBeInTheDocument();
  expect(screen.getByText("2 of 3 opened")).toBeInTheDocument();
  expect(screen.getByText("No upcoming deadlines")).toBeInTheDocument();
  expect(screen.getByText("Subnet masks, step by step")).toBeInTheDocument();
  expect(screen.getByText(/Helped me 12/)).toBeInTheDocument();
});

it("updates Overview when Course filter and Class/Mine toggle change", async () => {
  const get = jest.fn().mockResolvedValue(sampleOverview);
  const { ResourcesPage } = await import("../../ResourcesPage.view");
  render(
    <ResourcesPage
      service={new ResourcesApiService({ get }, createWriter())}
    />,
  );

  await screen.findByText("Computer Networks", { selector: "strong" });

  fireEvent.change(screen.getByLabelText("Filter by course"), {
    target: { value: "course-net" },
  });
  await waitFor(() =>
    expect(get).toHaveBeenCalledWith("/resources/overview?courseId=course-net"),
  );

  fireEvent.click(screen.getByRole("button", { name: "Mine" }));
  await waitFor(() =>
    expect(get).toHaveBeenCalledWith(
      "/resources/overview?courseId=course-net&scope=mine",
    ),
  );
});

it("opens Sheets & labs filtered to that course when clicking 'to do'", async () => {
  const get = jest.fn().mockImplementation((path: string) => {
    if (path.startsWith("/resources/overview")) {
      return Promise.resolve(sampleOverview);
    }
    if (path.startsWith("/resources/sheets-labs")) {
      return Promise.resolve({
        items: [
          {
            id: "sheet-4",
            kind: "sheet",
            title: "Sheet 4",
            courseName: "Computer Networks",
            dueAt: "2026-12-20T23:59:00Z",
            resourceUrl: "https://example.com/sheet4.pdf",
            submissionUrl: "https://example.com/submit",
            submissionStatus: "unsubmitted",
            submittedAt: null,
          },
        ],
      });
    }
    return Promise.resolve({ items: [] });
  });

  // Render through ResourcesRoute so tab key remounts ResourcesPage when URL tab changes
  const { ResourcesPage } = await import("../../ResourcesPage.view");
  const service = new ResourcesApiService({ get }, createWriter());
  const { unmount } = render(<ResourcesPage service={service} />);

  const todoLink = await screen.findByRole("link", {
    name: /Computer Networks Sheets & labs: 4 to do/,
  });
  expect(todoLink.getAttribute("href")).toBe(
    "/resources?tab=sheets&courseId=course-net&status=unsubmitted",
  );
  unmount();

  window.history.replaceState(
    null,
    "",
    "/resources?tab=sheets&courseId=course-net&status=unsubmitted",
  );
  render(<ResourcesPage service={service} />);

  expect(
    await screen.findByRole("heading", { name: "Sheets & Labs" }),
  ).toBeInTheDocument();
  expect(get).toHaveBeenCalledWith(
    "/resources/sheets-labs?courseId=course-net&submissionStatus=unsubmitted",
  );
});

it("submits Classmate Help, votes 'Helped me', and allows moderation approval", async () => {
  const get = jest.fn().mockImplementation((path: string) => {
    if (path.startsWith("/resources/sheets-labs")) {
      return Promise.resolve({
        items: [
          {
            id: "sheet-4",
            kind: "sheet",
            title: "Sheet 4",
            courseName: "Computer Networks",
            dueAt: null,
            resourceUrl: null,
            submissionUrl: null,
            submissionStatus: "unsubmitted",
            submittedAt: null,
          },
        ],
      });
    }
    return Promise.resolve(sampleOverview);
  });
  const post = jest.fn().mockImplementation((path: string) => {
    if (path.endsWith("/helped")) {
      return Promise.resolve({
        helpId: "help-1",
        helpfulCount: 13,
        viewerHelped: true,
      });
    }
    return Promise.resolve({
      ...sampleOverview.classmateHelp![0],
      status: "pending",
    });
  });
  const patch = jest.fn().mockResolvedValue({
    ...sampleOverview.pendingClassmateHelp![0],
    status: "approved",
  });

  const { ResourcesPage } = await import("../../ResourcesPage.view");
  render(
    <ResourcesPage
      service={new ResourcesApiService({ get }, createWriter({ post, patch }))}
    />,
  );

  // Vote "Helped me"
  const voteBtn = await screen.findByRole("button", { name: /Helped me 12/ });
  fireEvent.click(voteBtn);
  expect(
    await screen.findByRole("button", { name: /Helped me 13/ }),
  ).toHaveAttribute("aria-pressed", "true");
  expect(post).toHaveBeenCalledWith(
    "/resources/classmate-help/help-1/helped",
    {},
  );

  // Approve pending moderation item
  fireEvent.click(screen.getByRole("button", { name: "Approve" }));
  await waitFor(() =>
    expect(patch).toHaveBeenCalledWith(
      "/resources/classmate-help/help-pending-1/moderation",
      { status: "approved" },
    ),
  );

  // Open Contribute form and submit
  fireEvent.click(screen.getByRole("button", { name: "+ Contribute" }));
  await screen.findByRole("option", { name: /Sheet 4 · Computer Networks/ });
  fireEvent.change(screen.getByLabelText("Title"), {
    target: { value: "Binary mask shortcut" },
  });
  fireEvent.change(screen.getByLabelText("Your walkthrough or tip"), {
    target: { value: "Memorize powers of two from 128 down to 1." },
  });
  const submitBtn = screen.getByRole("button", { name: "Submit for approval" });
  expect(submitBtn).toBeDisabled();
  fireEvent.click(
    screen.getByLabelText(
      "I confirm this material contains no solutions to graded work.",
    ),
  );
  expect(submitBtn).not.toBeDisabled();
  fireEvent.click(submitBtn);

  await waitFor(() =>
    expect(post).toHaveBeenCalledWith("/resources/classmate-help", {
      resourceId: "sheet-4",
      title: "Binary mask shortcut",
      category: "explanation",
      body: "Memorize powers of two from 128 down to 1.",
      resourceUrl: null,
      noGradedSolutionsConfirmed: true,
    }),
  );
});

it("supports Arabic RTL rendering and section retry on error", async () => {
  const { ResourcesPage } = await import("../../ResourcesPage.view");
  const get = jest
    .fn()
    .mockRejectedValueOnce(new Error("Network offline"))
    .mockResolvedValueOnce(sampleOverview);

  render(
    <ResourcesPage
      locale="ar"
      service={new ResourcesApiService({ get }, createWriter())}
    />,
  );

  expect(
    await screen.findByRole("heading", { name: "كمّل من مطرح ما وقفت" }),
  ).toBeInTheDocument();
  expect(
    screen.getByText("مش قادرين نعرض نشاط المذاكرة دلوقتي."),
  ).toBeInTheDocument();

  const retryButtons = screen.getAllByRole("button", {
    name: "إعادة المحاولة",
  });
  expect(retryButtons.length).toBe(5);
  fireEvent.click(retryButtons[0]);

  expect(
    await screen.findByText("ملاحظاتك وحلولك خاصة بيك لوحدك"),
  ).toBeInTheDocument();
  expect(ResourcesRoute).toBeDefined();
});
