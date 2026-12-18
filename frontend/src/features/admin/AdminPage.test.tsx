/// <reference types="jest" />
import "@testing-library/jest-dom";
import {
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { AppConfigProvider } from "../../controllers/AppConfigContext";
import type {
  AdminAuditLogDto,
  AdminClassDto,
  AdminEnrollmentRequestDto,
  AdminModerationDto,
  AdminOverviewDto,
  AdminResourceDto,
  AdminUserDto,
} from "../../models/interfaces/admin.dto";
import { AdminApiService } from "../../services/AdminApiService";
import { AdminPage } from "./AdminPage.view";
import { AdminRoute } from "./AdminRoute";

const overviewFixture: AdminOverviewDto = {
  metrics: {
    totalUsers: 42,
    adminCount: 3,
    mfaEnabledUsers: 20,
    totalCourses: 8,
    activeCourses: 5,
    pendingEnrollmentRequests: 4,
    totalResources: 30,
    unreleasedResources: 6,
    cachedPdfCount: 7,
    cachedPdfBytes: 2048,
    openChatReports: 2,
    activeChatMutes: 1,
    lockedChatRooms: 1,
    studyMinutesLast7Days: 320,
  },
  recentAuditLogs: [
    {
      id: "audit-recent",
      actorId: "u1",
      actorUsername: "sara",
      action: "UPDATE_USER_ROLES",
      targetType: "USER",
      targetId: "u2",
      summary: "Updated roles for @omar",
      reason: null,
      createdAt: "2026-01-10T10:00:00Z",
    },
  ],
};

const usersFixture: ReadonlyArray<AdminUserDto> = [
  {
    id: "u1",
    username: "sara",
    email: "sara@example.test",
    roleCodes: ["ADMIN", "STUDENT"],
    hasPassword: true,
    hasGoogle: false,
    mfaStatus: "ACTIVE",
    enrolledCoursesCount: 2,
    createdAt: "2025-09-01T10:00:00Z",
  },
  {
    id: "u2",
    username: "omar",
    email: "omar@example.test",
    roleCodes: ["STUDENT"],
    hasPassword: true,
    hasGoogle: true,
    mfaStatus: "NONE",
    enrolledCoursesCount: 1,
    createdAt: "2025-10-01T10:00:00Z",
  },
];

const classesFixture: ReadonlyArray<AdminClassDto> = [
  {
    id: "c1",
    name: "Algorithms",
    code: "CSE301",
    description: "Graphs and complexity",
    lecturerName: "Dr. Mona",
    teachingAssistants: "Eng. Ali",
    semester: "Fall",
    academicYear: "2025/2026",
    academicLevel: 3,
    bylawsYear: 2024,
    status: "active",
    memberCount: 12,
    pendingRequestsCount: 1,
    resourceCount: 4,
    scheduleCount: 2,
    eventCount: 1,
    leaders: [{ userId: "u2", username: "omar", role: "LEADER" }],
    createdAt: "2025-09-01T10:00:00Z",
  },
  {
    id: "c2",
    name: "Data Structures",
    code: "CSE201",
    description: "Trees and heaps",
    lecturerName: "Dr. Hany",
    teachingAssistants: null,
    semester: "Spring",
    academicYear: "2025/2026",
    academicLevel: 2,
    bylawsYear: 2024,
    status: "active",
    memberCount: 8,
    pendingRequestsCount: 0,
    resourceCount: 2,
    scheduleCount: 1,
    eventCount: 0,
    leaders: [],
    createdAt: "2025-02-01T10:00:00Z",
  },
];

const requestsFixture: ReadonlyArray<AdminEnrollmentRequestDto> = [
  {
    id: "req1",
    courseId: "c1",
    courseName: "Algorithms",
    courseCode: "CSE301",
    userId: "u2",
    username: "omar",
    email: "omar@example.test",
    status: "pending",
    note: "Please add me",
    rejectionReason: null,
    createdAt: "2026-01-05T10:00:00Z",
    reviewedAt: null,
  },
  {
    id: "req2",
    courseId: "c1",
    courseName: "Algorithms",
    courseCode: "CSE301",
    userId: "u3",
    username: "nour",
    email: "nour@example.test",
    status: "pending",
    note: null,
    rejectionReason: null,
    createdAt: "2026-01-06T10:00:00Z",
    reviewedAt: null,
  },
];

const resourcesFixture: ReadonlyArray<AdminResourceDto> = [
  {
    id: "res1",
    courseId: "c1",
    courseName: "Algorithms",
    courseCode: "CSE301",
    kind: "sheet",
    title: "Graph Sheet",
    resourceUrl: "https://example.test/graph.pdf",
    released: true,
    cached: true,
    cachedBytes: 1024,
    cachedAt: "2026-01-08T10:00:00Z",
    createdAt: "2026-01-01T10:00:00Z",
  },
  {
    id: "res2",
    courseId: "c1",
    courseName: "Algorithms",
    courseCode: "CSE301",
    kind: "lab",
    title: "Sorting Lab",
    resourceUrl: null,
    released: false,
    cached: false,
    cachedBytes: null,
    cachedAt: null,
    createdAt: "2026-01-02T10:00:00Z",
  },
];

const moderationFixture: AdminModerationDto = {
  openReports: [
    {
      id: "rep1",
      messageId: "m1",
      roomId: "room1",
      classId: "c1",
      courseName: "Algorithms",
      roomType: "course",
      messageBody: "spam link",
      messageStatus: "ACTIVE",
      messageAuthorId: "u2",
      messageAuthorUsername: "omar",
      reporterId: "u3",
      reporterUsername: "nour",
      reason: "spam",
      note: "Repeated links",
      status: "OPEN",
      createdAt: "2026-01-09T10:00:00Z",
    },
  ],
  lockedRooms: [
    {
      id: "room1",
      classId: "c1",
      courseName: "Algorithms",
      roomType: "course",
      createdAt: "2026-01-09T11:00:00Z",
    },
  ],
  activeMutes: [
    {
      id: "mute1",
      classId: "c1",
      courseName: "Algorithms",
      userId: "u2",
      username: "omar",
      mutedByUsername: "sara",
      reason: "flooding",
      expiresAt: "2026-01-15T10:00:00Z",
      createdAt: "2026-01-09T12:00:00Z",
    },
  ],
};

const auditFixture: ReadonlyArray<AdminAuditLogDto> = [
  {
    id: "audit-1",
    actorId: "u1",
    actorUsername: "sara",
    action: "UPDATE_USER_ROLES",
    targetType: "USER",
    targetId: "u2",
    summary: "Updated roles for @omar",
    reason: "Needs admin",
    createdAt: "2026-01-10T10:00:00Z",
  },
  {
    id: "audit-2",
    actorId: "u1",
    actorUsername: "sara",
    action: "SET_RESOURCE_RELEASE",
    targetType: "RESOURCE",
    targetId: "res1",
    summary: "Unpublished Graph Sheet",
    reason: null,
    createdAt: "2026-01-11T10:00:00Z",
  },
];

function setup() {
  const users = [...usersFixture];
  const classes = [...classesFixture];
  const requests = [...requestsFixture];
  const resources = [...resourcesFixture];
  let moderation = moderationFixture;

  const get = jest.fn(async (path: string) => {
    if (path === "/admin/overview") return overviewFixture;
    if (path.startsWith("/admin/users")) {
      const url = new URL(path, "https://example.test");
      const q = (url.searchParams.get("q") ?? "").toLowerCase();
      const role = url.searchParams.get("role");
      return {
        items: users.filter(
          (user) =>
            (!q ||
              user.username.toLowerCase().includes(q) ||
              user.email.toLowerCase().includes(q)) &&
            (!role || user.roleCodes.includes(role)),
        ),
      };
    }
    if (path.startsWith("/admin/classes")) {
      const url = new URL(path, "https://example.test");
      const q = (url.searchParams.get("q") ?? "").toLowerCase();
      const statusFilter = url.searchParams.get("status");
      const semesterFilter = (
        url.searchParams.get("semester") ?? ""
      ).toLowerCase();
      return {
        items: classes.filter(
          (course) =>
            (!q ||
              course.name.toLowerCase().includes(q) ||
              (course.code ?? "").toLowerCase().includes(q)) &&
            (!statusFilter || course.status === statusFilter) &&
            (!semesterFilter ||
              (course.semester ?? "").trim().toLowerCase() === semesterFilter),
        ),
      };
    }
    if (path.startsWith("/admin/enrollment-requests")) {
      const url = new URL(path, "https://example.test");
      const statusFilter = url.searchParams.get("status");
      return {
        items: statusFilter
          ? requests.filter((item) => item.status === statusFilter)
          : [...requests],
      };
    }
    if (path.startsWith("/admin/resources")) return { items: [...resources] };
    if (path === "/admin/moderation") return moderation;
    if (path.startsWith("/admin/audit-logs"))
      return { items: [...auditFixture] };
    throw new Error(`Unexpected GET ${path}`);
  });

  const post = jest.fn(async (path: string, body: Record<string, unknown>) => {
    if (path === "/admin/classes") {
      const created: AdminClassDto = {
        ...classesFixture[0],
        id: "c-new",
        name: String(body.name),
        code: body.code === undefined ? null : String(body.code),
        description:
          body.description === undefined ? null : String(body.description),
        status: body.status as AdminClassDto["status"],
        leaders: [],
      };
      classes.unshift(created);
      return created;
    }
    throw new Error(`Unexpected POST ${path}`);
  });

  const put = jest.fn(async (path: string, body: Record<string, unknown>) => {
    if (path.startsWith("/admin/users/") && path.endsWith("/roles")) {
      const userId = path.split("/")[3];
      const index = users.findIndex((user) => user.id === userId);
      if (index < 0) throw new Error("Missing user");
      const updated = {
        ...users[index],
        roleCodes: body.roleCodes as ReadonlyArray<string>,
      };
      users[index] = updated;
      return updated;
    }
    if (path.endsWith("/leader")) {
      const courseId = path.split("/")[3];
      const course = classes.find((item) => item.id === courseId);
      if (!course) throw new Error("Missing class");
      const user = users.find((item) => item.id === body.userId);
      return {
        ...course,
        leaders: [
          {
            userId: String(body.userId),
            username: user?.username ?? "",
            role: body.classRole as "LEADER",
          },
        ],
      };
    }
    throw new Error(`Unexpected PUT ${path}`);
  });

  const patch = jest.fn(async (path: string, body: Record<string, unknown>) => {
    if (path.startsWith("/admin/enrollment-requests/")) {
      const requestId = path.split("/")[3];
      const request = requests.find((item) => item.id === requestId);
      if (!request) throw new Error("Missing request");
      return {
        ...request,
        status: body.decision,
        rejectionReason: body.rejectionReason ?? null,
        reviewedAt: "2026-01-12T10:00:00Z",
      };
    }
    if (path.endsWith("/release")) {
      const resourceId = path.split("/")[3];
      const resource = resources.find((item) => item.id === resourceId);
      if (!resource) throw new Error("Missing resource");
      return { ...resource, released: Boolean(body.released) };
    }
    if (path.startsWith("/admin/moderation/reports/")) return undefined;
    if (path.startsWith("/admin/moderation/rooms/")) {
      moderation = { ...moderation, lockedRooms: [] };
      return undefined;
    }
    throw new Error(`Unexpected PATCH ${path}`);
  });

  const del = jest.fn(async (path: string) => {
    if (path.startsWith("/admin/users/") && path.includes("/mfa")) {
      const userId = path.split("/")[3];
      const index = users.findIndex((user) => user.id === userId);
      if (index < 0) throw new Error("Missing user");
      const updated = { ...users[index], mfaStatus: "NONE" as const };
      users[index] = updated;
      return updated;
    }
    if (path.endsWith("/cache")) return undefined;
    if (path.startsWith("/admin/moderation/mutes/")) return undefined;
    throw new Error(`Unexpected DELETE ${path}`);
  });

  const service = new AdminApiService(
    { get },
    { post, put, patch, delete: del },
  );
  return { service, get, post, put, patch, del };
}

function renderPage(service: AdminApiService, path = "/admin") {
  return render(
    <MemoryRouter
      initialEntries={[path]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <AppConfigProvider>
        <AdminPage service={service} />
      </AppConfigProvider>
    </MemoryRouter>,
  );
}

function itemByText(
  container: HTMLElement,
  text: string | RegExp,
): HTMLElement {
  const match = within(container)
    .getAllByRole("listitem")
    .find((item) => within(item).queryByText(text));
  if (!match) throw new Error(`No list item containing ${String(text)}`);
  return match;
}

beforeEach(() => {
  window.localStorage.clear();
  window.history.replaceState(null, "", "/admin");
});

it("renders overview metrics, recent audit, tabs, and the dashboard toggle", async () => {
  const { service, get } = setup();
  renderPage(service);

  expect(
    await screen.findByRole("heading", { name: "Admin console" }),
  ).toBeVisible();
  expect(await screen.findByText("Total users")).toBeVisible();
  expect(get).toHaveBeenCalledWith("/admin/overview");
  expect(screen.getByText("42")).toBeVisible();
  expect(screen.getByText("2 KB")).toBeVisible();
  expect(screen.getByText("Updated roles for @omar")).toBeVisible();
  expect(
    screen.getByRole("link", { name: "Student dashboard" }),
  ).toHaveAttribute("href", "/dashboard");
  expect(
    screen.getByRole("link", { name: "Users & security" }),
  ).toHaveAttribute("href", "/admin?tab=users");
  expect(
    screen.getByRole("link", { name: "Overview", current: "page" }),
  ).toBeVisible();
});

it("renders Arabic strings and RTL direction with a toggle back to the student dashboard", async () => {
  window.localStorage.setItem("rafiq-locale", "ar");
  const { service } = setup();
  renderPage(service);

  expect(
    await screen.findByRole("heading", { name: "لوحة الإدارة" }),
  ).toBeVisible();
  expect(screen.getByRole("main")).toHaveAttribute("dir", "rtl");
  expect(screen.getByRole("link", { name: "لوحة الطالب" })).toHaveAttribute(
    "href",
    "/dashboard",
  );
  expect(
    screen.getByRole("link", { name: "المستخدمون والأمان" }),
  ).toBeVisible();
});

it("does not load users until a search or the admins filter is applied", async () => {
  const { service, get } = setup();
  renderPage(service, "/admin?tab=users");

  expect(
    await screen.findByText(
      "Search by username or email, or choose “All admins” to load accounts.",
    ),
  ).toBeVisible();
  expect(screen.queryByText("@sara")).toBeNull();
  expect(screen.queryByText("@omar")).toBeNull();
  expect(
    get.mock.calls.some(([path]) => String(path).startsWith("/admin/users")),
  ).toBe(false);

  const filter = screen.getByLabelText("Role filter");
  expect(
    within(filter)
      .getAllByRole("option")
      .map((option) => option.textContent),
  ).toEqual(["Select a filter", "All admins"]);
  fireEvent.click(screen.getByRole("button", { name: "Apply" }));
  expect(
    get.mock.calls.some(([path]) => String(path).startsWith("/admin/users")),
  ).toBe(false);

  fireEvent.change(filter, { target: { value: "ADMIN" } });
  fireEvent.click(screen.getByRole("button", { name: "Apply" }));

  await waitFor(() => {
    expect(get).toHaveBeenCalledWith("/admin/users?role=ADMIN");
  });
  expect(await screen.findByText("@sara")).toBeVisible();
  expect(screen.queryByText("@omar")).toBeNull();
});

it("updates user roles and resets MFA from the users tab", async () => {
  const { service, get, put, del } = setup();
  renderPage(service, "/admin?tab=users");

  fireEvent.change(screen.getByLabelText("Search users"), {
    target: { value: "omar" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Apply" }));
  await waitFor(() => {
    expect(get).toHaveBeenCalledWith("/admin/users?q=omar");
  });

  const omarItem = await waitFor(() => {
    const list = screen.getByRole("main");
    return itemByText(list, "@omar");
  });
  fireEvent.click(within(omarItem).getByRole("button", { name: "Make admin" }));
  await waitFor(() => {
    expect(put).toHaveBeenCalledWith("/admin/users/u2/roles", {
      roleCodes: ["STUDENT", "ADMIN"],
      reason: undefined,
    });
  });
  expect(await screen.findByText("Updated roles for @omar.")).toBeVisible();

  fireEvent.change(screen.getByLabelText("Search users"), {
    target: { value: "sara" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Apply" }));
  await waitFor(() => {
    expect(get).toHaveBeenCalledWith("/admin/users?q=sara");
  });

  const saraItem = await waitFor(() =>
    itemByText(screen.getByRole("main"), "@sara"),
  );
  fireEvent.click(within(saraItem).getByRole("button", { name: "Reset MFA" }));
  await waitFor(() => {
    expect(del).toHaveBeenCalledWith("/admin/users/u1/mfa");
  });
  expect(await screen.findByText("Cleared MFA for @sara.")).toBeVisible();
});

it("filters classes by semester from the classes toolbar", async () => {
  const { service, get } = setup();
  renderPage(service, "/admin?tab=classes");

  await screen.findByText("Algorithms");
  const semesterSelect = screen.getByLabelText("Semester");
  await waitFor(() => {
    expect(
      within(semesterSelect)
        .getAllByRole("option")
        .map((option) => option.textContent),
    ).toEqual(["All semesters", "Fall", "Spring"]);
  });

  fireEvent.change(semesterSelect, { target: { value: "Spring" } });
  fireEvent.click(screen.getByRole("button", { name: "Apply" }));

  await waitFor(() => {
    expect(get).toHaveBeenCalledWith("/admin/classes?semester=Spring");
  });
  expect(await screen.findByText("Data Structures")).toBeVisible();
  expect(screen.queryByText("Algorithms")).toBeNull();
});

it("creates a class and assigns a class leader", async () => {
  const { service, get, post, put } = setup();
  renderPage(service, "/admin?tab=classes");

  await screen.findByText("Algorithms");
  fireEvent.click(screen.getByRole("button", { name: "New class" }));
  fireEvent.change(screen.getByLabelText("Class name"), {
    target: { value: "Discrete Math" },
  });
  fireEvent.change(screen.getByLabelText("Class code"), {
    target: { value: "MTH201" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Create class" }));

  await waitFor(() => {
    expect(post).toHaveBeenCalledWith(
      "/admin/classes",
      expect.objectContaining({
        name: "Discrete Math",
        code: "MTH201",
        status: "active",
      }),
    );
  });
  expect(
    await screen.findByText("Created class “Discrete Math”."),
  ).toBeVisible();

  const createdItem = itemByText(screen.getByRole("main"), "Discrete Math");
  expect(
    get.mock.calls.some(([path]) => String(path).startsWith("/admin/users")),
  ).toBe(false);
  fireEvent.click(
    within(createdItem).getByRole("button", { name: "Assign class role" }),
  );
  expect(
    screen.getByText(
      "Search by username or email, then pick the user from the results.",
    ),
  ).toBeVisible();
  fireEvent.click(screen.getByRole("button", { name: "Search" }));
  expect(
    get.mock.calls.some(([path]) => String(path).startsWith("/admin/users")),
  ).toBe(false);

  fireEvent.change(screen.getByLabelText("Search users"), {
    target: { value: "omar" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Search" }));
  await waitFor(() => {
    expect(get).toHaveBeenCalledWith("/admin/users?q=omar");
  });
  const omarResult = await screen.findByRole("button", {
    name: "@omar · omar@example.test",
  });
  expect(
    screen.getByRole("button", { name: "Save class role" }),
  ).toBeDisabled();
  fireEvent.click(omarResult);
  expect(omarResult).toHaveAttribute("aria-pressed", "true");
  expect(
    within(screen.getByLabelText("Class role"))
      .getAllByRole("option")
      .map((option) => option.textContent),
  ).toEqual(["Class leader", "Moderator", "Student"]);
  fireEvent.click(screen.getByRole("button", { name: "Save class role" }));

  await waitFor(() => {
    expect(put).toHaveBeenCalledWith("/admin/classes/c-new/leader", {
      userId: "u2",
      classRole: "LEADER",
      reason: undefined,
    });
  });
  expect(
    await screen.findByText("Assigned @omar in Discrete Math."),
  ).toBeVisible();
});

it("shows an empty state when no users match the class role search", async () => {
  const { service, get } = setup();
  renderPage(service, "/admin?tab=classes");

  await screen.findByText("Algorithms");
  const algorithmsItem = itemByText(screen.getByRole("main"), "Algorithms");
  fireEvent.click(
    within(algorithmsItem).getByRole("button", { name: "Assign class role" }),
  );
  fireEvent.change(screen.getByLabelText("Search users"), {
    target: { value: "zzz" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Search" }));

  await waitFor(() => {
    expect(get).toHaveBeenCalledWith("/admin/users?q=zzz");
  });
  expect(await screen.findByText("No users match this search.")).toBeVisible();
});

it("approves and rejects enrollment requests", async () => {
  const { service, patch } = setup();
  renderPage(service, "/admin?tab=requests");

  await screen.findByText("@nour");
  const nourItem = itemByText(screen.getByRole("main"), "@nour");
  fireEvent.change(within(nourItem).getByLabelText("Rejection reason"), {
    target: { value: "Class is full" },
  });
  fireEvent.click(within(nourItem).getByRole("button", { name: "Reject" }));
  await waitFor(() => {
    expect(patch).toHaveBeenCalledWith("/admin/enrollment-requests/req2", {
      decision: "rejected",
      rejectionReason: "Class is full",
    });
  });
  expect(await screen.findByText("Rejected @nour’s request.")).toBeVisible();

  const omarItem = itemByText(screen.getByRole("main"), "@omar");
  fireEvent.click(within(omarItem).getByRole("button", { name: "Approve" }));
  await waitFor(() => {
    expect(patch).toHaveBeenCalledWith("/admin/enrollment-requests/req1", {
      decision: "approved",
      rejectionReason: undefined,
    });
  });
  expect(
    await screen.findByText("Approved @omar to join the class."),
  ).toBeVisible();
});

it("toggles resource release and purges the cached PDF", async () => {
  const { service, patch, del } = setup();
  renderPage(service, "/admin?tab=resources");

  const sheetItem = await waitFor(() => {
    const list = screen.getByRole("main");
    return itemByText(list, "Graph Sheet");
  });
  fireEvent.click(within(sheetItem).getByRole("button", { name: "Unpublish" }));
  await waitFor(() => {
    expect(patch).toHaveBeenCalledWith("/admin/resources/res1/release", {
      released: false,
      reason: undefined,
    });
  });
  expect(await screen.findByText("Unpublished “Graph Sheet”.")).toBeVisible();

  const updatedItem = itemByText(screen.getByRole("main"), "Graph Sheet");
  fireEvent.click(
    within(updatedItem).getByRole("button", { name: "Purge PDF cache" }),
  );
  await waitFor(() => {
    expect(del).toHaveBeenCalledWith("/admin/resources/res1/cache");
  });
  expect(
    await screen.findByText("Purged cached PDF for “Graph Sheet”."),
  ).toBeVisible();
});

it("resolves reports, unlocks rooms, and lifts mutes in moderation", async () => {
  const { service, patch, del } = setup();
  renderPage(service, "/admin?tab=moderation");

  const reportItem = await waitFor(() => {
    const list = screen.getByRole("main");
    return itemByText(list, "spam link");
  });
  fireEvent.click(
    within(reportItem).getByLabelText("Also delete the reported message"),
  );
  fireEvent.click(
    within(reportItem).getByRole("button", { name: "Action report" }),
  );
  await waitFor(() => {
    expect(patch).toHaveBeenCalledWith("/admin/moderation/reports/rep1", {
      status: "ACTIONED",
      deleteMessage: true,
    });
  });
  expect(await screen.findByText("Report marked as actioned.")).toBeVisible();

  const roomItem = itemByText(screen.getByRole("main"), "Algorithms");
  fireEvent.click(
    within(roomItem).getByRole("button", { name: "Unlock room" }),
  );
  await waitFor(() => {
    expect(patch).toHaveBeenCalledWith("/admin/moderation/rooms/room1/lock", {
      locked: false,
      reason: undefined,
    });
  });
  expect(await screen.findByText("Chat room unlocked.")).toBeVisible();

  const muteItem = itemByText(screen.getByRole("main"), "@omar");
  fireEvent.click(within(muteItem).getByRole("button", { name: "Lift mute" }));
  await waitFor(() => {
    expect(del).toHaveBeenCalledWith("/admin/moderation/mutes/mute1");
  });
  expect(await screen.findByText("Chat mute lifted.")).toBeVisible();
});

it("filters audit log entries", async () => {
  const { service, get } = setup();
  renderPage(service, "/admin?tab=audit");

  expect(await screen.findByText("Updated roles for @omar")).toBeVisible();
  fireEvent.change(screen.getByLabelText("Action filter"), {
    target: { value: "UPDATE_USER_ROLES" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Apply" }));

  await waitFor(() => {
    expect(get).toHaveBeenCalledWith(
      "/admin/audit-logs?action=UPDATE_USER_ROLES&limit=50",
    );
  });
});

describe("AdminRoute", () => {
  function renderRoute(
    status: "loading" | "signed-in" | "signed-out" | "error",
    account: { userId: string; username: string; roleCodes: string[] } | null,
  ) {
    return render(
      <MemoryRouter>
        <AdminRoute status={status} account={account} locale="en">
          <div>Admin console content</div>
        </AdminRoute>
      </MemoryRouter>,
    );
  }

  it("prompts signed-out visitors to log in", () => {
    renderRoute("signed-out", null);
    expect(
      screen.getByRole("link", { name: "Log in to continue" }),
    ).toBeVisible();
    expect(screen.queryByText("Admin console content")).toBeNull();
  });

  it("blocks signed-in non-admin users and links back to the student dashboard", () => {
    renderRoute("signed-in", {
      userId: "u2",
      username: "omar",
      roleCodes: ["STUDENT"],
    });
    expect(screen.getByRole("heading", { name: "Admins only" })).toBeVisible();
    expect(
      screen.getByRole("link", { name: "Back to student dashboard" }),
    ).toHaveAttribute("href", "/dashboard");
    expect(screen.queryByText("Admin console content")).toBeNull();
  });

  it("renders the admin console for an admin account", () => {
    renderRoute("signed-in", {
      userId: "u1",
      username: "sara",
      roleCodes: ["ADMIN", "STUDENT"],
    });
    expect(screen.getByText("Admin console content")).toBeVisible();
  });
});
