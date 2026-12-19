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
  AssignmentItemDto,
  CalendarEventDto,
  CourseEventDto,
  DashboardOverviewDto,
  LectureScheduleDto,
  StudySessionDto,
  TaskDto,
} from "../../models/interfaces/dashboard.dto";
import type { PendingEnrollmentRequestDto } from "../../models/interfaces/classes.dto";
import { ClassesApiService } from "../../services/ClassesApiService";
import { DashboardApiService } from "../../services/DashboardApiService";
import { DashboardPage } from "./DashboardPage.view";

function localIso(dayOffset: number, hour = 10, minute = 0): string {
  const date = new Date();
  date.setDate(date.getDate() + dayOffset);
  date.setHours(hour, minute, 0, 0);
  return date.toISOString();
}

const lectureEvent: CalendarEventDto = {
  id: "lecture:schedule-1",
  type: "lecture",
  title: "Algorithms Lecture",
  courseId: "course-1",
  courseName: "Algorithms",
  courseCode: "CSE301",
  startsAt: localIso(0, 9),
  endsAt: localIso(0, 10),
  allDay: false,
  location: "Hall A",
  status: "scheduled",
  href: "/classes/course-1?tab=resources",
  resourceId: null,
  taskId: null,
  scheduleId: "schedule-1",
  eventId: null,
};

const assignmentEvent: CalendarEventDto = {
  id: "assignment:res-1",
  type: "assignment",
  title: "Graph Sheet 1",
  courseId: "course-1",
  courseName: "Algorithms",
  courseCode: "CSE301",
  startsAt: localIso(1, 12),
  endsAt: null,
  allDay: false,
  location: null,
  status: "unsubmitted",
  href: "/classes/course-1?tab=resources",
  resourceId: "res-1",
  taskId: null,
  scheduleId: null,
  eventId: null,
};

const examEvent: CalendarEventDto = {
  id: "event:evt-1",
  type: "exam",
  title: "Midterm Exam",
  courseId: "course-1",
  courseName: "Algorithms",
  courseCode: "CSE301",
  startsAt: localIso(2, 12),
  endsAt: null,
  allDay: false,
  location: "Hall B",
  status: "scheduled",
  href: "/classes/course-1?tab=resources",
  resourceId: null,
  taskId: null,
  scheduleId: null,
  eventId: "evt-1",
};

const taskEvent: CalendarEventDto = {
  id: "task:task-1",
  type: "task",
  title: "Write notes",
  courseId: "course-1",
  courseName: "Algorithms",
  courseCode: "CSE301",
  startsAt: localIso(3, 18),
  endsAt: null,
  allDay: false,
  location: null,
  status: "todo",
  href: "/dashboard?tab=planner&task=task-1",
  resourceId: null,
  taskId: "task-1",
  scheduleId: null,
  eventId: null,
};

const studyEvent: CalendarEventDto = {
  id: "study:session-1",
  type: "study",
  title: "Graph practice",
  courseId: "course-1",
  courseName: "Algorithms",
  courseCode: "CSE301",
  startsAt: localIso(4, 16),
  endsAt: localIso(4, 17),
  allDay: false,
  location: null,
  status: "planned",
  href: "/dashboard?tab=planner",
  resourceId: null,
  taskId: null,
  scheduleId: null,
  eventId: null,
};

const calendarEvents: ReadonlyArray<CalendarEventDto> = [
  lectureEvent,
  assignmentEvent,
  examEvent,
  taskEvent,
  studyEvent,
];

const overviewFixture: DashboardOverviewDto = {
  displayName: "test-student",
  courses: [
    {
      id: "course-1",
      name: "Algorithms",
      code: "CSE301",
      status: "active",
      lecturesTotal: 4,
      lecturesOpened: 2,
      assignmentsTotal: 4,
      assignmentsDone: 1,
      progressPercent: 38,
      health: "at_risk",
      canManage: true,
      nextDeadlineAt: localIso(1, 12),
      nextDeadlineTitle: "Graph Sheet 1",
    },
    {
      id: "course-2",
      name: "Networks",
      code: "CSE334",
      status: "active",
      lecturesTotal: 3,
      lecturesOpened: 3,
      assignmentsTotal: 2,
      assignmentsDone: 2,
      progressPercent: 100,
      health: "on_track",
      canManage: false,
      nextDeadlineAt: null,
      nextDeadlineTitle: null,
    },
  ],
  recentActivity: [
    {
      id: "resource_opened:res-1",
      type: "resource_opened",
      title: "Graph Sheet 1",
      courseId: "course-1",
      courseName: "Algorithms",
      href: "/classes/course-1?tab=resources",
      occurredAt: localIso(-1, 14),
    },
  ],
  study: {
    todayMinutes: 25,
    weekMinutes: 130,
    weeklyGoalMinutes: 300,
    streakDays: 3,
    activeDaysThisWeek: 4,
    sessionsThisWeek: 3,
    daily: Array.from({ length: 7 }, (_, index) => ({
      date: localIso(index - 6).slice(0, 10),
      minutes: index === 6 ? 25 : index % 2 === 0 ? 30 : 0,
    })),
  },
  upcoming: [lectureEvent, assignmentEvent, examEvent],
  weeklySummary: {
    studyMinutes: 130,
    previousStudyMinutes: 95,
    sessions: 3,
    tasksCompleted: 2,
    assignmentsSubmitted: 1,
    activityCount: 6,
  },
  briefing: {
    todayLectures: [lectureEvent],
    dueToday: [assignmentEvent],
    upcomingDeadlines: [assignmentEvent, examEvent],
    plannedSessions: [studyEvent],
  },
  recommendations: [
    {
      id: "due:assignment:res-1",
      kind: "due_soon",
      priority: "medium",
      courseId: "course-1",
      courseName: "Algorithms",
      resourceId: "res-1",
      resourceTitle: "Graph Sheet 1",
      dueAt: localIso(1, 12),
      date: localIso(1, 12).slice(0, 10),
      days: 1,
      count: null,
      href: "/classes/course-1?tab=resources",
    },
    {
      id: "study:none",
      kind: "no_study",
      priority: "low",
      courseId: null,
      courseName: null,
      resourceId: null,
      resourceTitle: null,
      dueAt: null,
      date: null,
      days: null,
      count: null,
      href: "/dashboard?tab=planner",
    },
  ],
};

const tasksFixture: ReadonlyArray<TaskDto> = [
  {
    id: "task-1",
    courseId: "course-1",
    courseName: "Algorithms",
    title: "Write notes",
    notes: "Summarize BFS",
    dueAt: localIso(3, 18),
    priority: "high",
    status: "todo",
    estimatedMinutes: 45,
    createdAt: localIso(-1),
    updatedAt: localIso(-1),
  },
  {
    id: "task-2",
    courseId: null,
    courseName: null,
    title: "Read chapter",
    notes: null,
    dueAt: null,
    priority: "normal",
    status: "done",
    estimatedMinutes: null,
    createdAt: localIso(-2),
    updatedAt: localIso(-2),
  },
];

const sessionsFixture: ReadonlyArray<StudySessionDto> = [
  {
    id: "session-1",
    courseId: "course-1",
    courseName: "Algorithms",
    taskId: "task-1",
    title: "Graph practice",
    startsAt: localIso(4, 16),
    endsAt: null,
    plannedMinutes: 60,
    actualMinutes: null,
    status: "planned",
    createdAt: localIso(-1),
    updatedAt: localIso(-1),
  },
];

const schedulesFixture: ReadonlyArray<LectureScheduleDto> = [
  {
    id: "schedule-1",
    courseId: "course-1",
    title: "Algorithms Lecture",
    location: "Hall A",
    dayOfWeek: 1,
    startTime: "09:00",
    endTime: "10:30",
    timezone: "Africa/Cairo",
    validFrom: localIso(0).slice(0, 10),
    validUntil: null,
    updatedAt: localIso(-1),
  },
];

const courseEventsFixture: ReadonlyArray<CourseEventDto> = [
  {
    id: "evt-1",
    courseId: "course-1",
    kind: "exam",
    title: "Midterm Exam",
    description: "Chapters 1-4",
    location: "Hall B",
    startsAt: localIso(2, 12),
    endsAt: null,
  },
];

const assignmentsFixture: ReadonlyArray<AssignmentItemDto> = [
  {
    id: "res-1",
    courseId: "course-1",
    kind: "sheet",
    title: "Graph Sheet 1",
    resourceUrl: "https://example.test/sheet.pdf",
    dueAt: localIso(1, 12),
    released: true,
  },
];

const pendingEnrollmentRequestsFixture: ReadonlyArray<PendingEnrollmentRequestDto> =
  [
    {
      id: "req-1",
      courseId: "course-1",
      courseName: "Algorithms",
      courseCode: "CSE301",
      userId: "u-5",
      username: "sara",
      status: "pending",
      note: "Group 2",
      createdAt: "2026-12-17T20:00:00Z",
    },
    {
      id: "req-2",
      courseId: "course-1",
      courseName: "Algorithms",
      courseCode: "CSE301",
      userId: "u-6",
      username: "omar",
      status: "pending",
      note: null,
      createdAt: "2026-12-18T09:00:00Z",
    },
  ];

function setup(overrides?: {
  readonly overview?: DashboardOverviewDto;
  readonly rejectOverviewOnce?: boolean;
}) {
  const overview = overrides?.overview ?? overviewFixture;
  let rejectOnce = overrides?.rejectOverviewOnce ?? false;
  const get = jest.fn(async (path: string) => {
    if (path === "/dashboard/overview") {
      if (rejectOnce) {
        rejectOnce = false;
        throw new Error("network");
      }
      return overview;
    }
    if (path === "/dashboard/tasks") return { items: tasksFixture };
    if (path === "/dashboard/study-sessions") return { items: sessionsFixture };
    if (path.startsWith("/dashboard/calendar")) {
      return { items: calendarEvents };
    }
    if (path.endsWith("/lecture-schedules")) return { items: schedulesFixture };
    if (path.endsWith("/events")) return { items: courseEventsFixture };
    if (path.endsWith("/assignments")) return { items: assignmentsFixture };
    throw new Error(`Unexpected GET ${path}`);
  });
  const post = jest.fn(async (path: string, body: Record<string, unknown>) => {
    if (path === "/dashboard/tasks") {
      return {
        ...tasksFixture[0],
        id: "task-new",
        ...body,
        status: "todo",
      };
    }
    if (path === "/dashboard/study-sessions") {
      return {
        ...sessionsFixture[0],
        id: "session-new",
        ...body,
        status: "planned",
      };
    }
    if (path.endsWith("/lecture-schedules")) {
      return { ...schedulesFixture[0], id: "schedule-new", ...body };
    }
    if (path.endsWith("/events")) {
      return { ...courseEventsFixture[0], id: "evt-new", ...body };
    }
    if (path.endsWith("/assignments")) {
      return { ...assignmentsFixture[0], id: "res-new", ...body };
    }
    throw new Error(`Unexpected POST ${path}`);
  });
  const put = jest.fn(async (_path: string, body: Record<string, unknown>) => ({
    weeklyMinutes: body.weeklyMinutes,
  }));
  const patch = jest.fn(async (path: string, body: Record<string, unknown>) => {
    if (path.startsWith("/dashboard/tasks/")) {
      return { ...tasksFixture[0], ...body };
    }
    if (path.startsWith("/dashboard/study-sessions/")) {
      return { ...sessionsFixture[0], ...body };
    }
    if (path.includes("/lecture-schedules/")) {
      return { ...schedulesFixture[0], ...body };
    }
    if (path.includes("/events/")) {
      return { ...courseEventsFixture[0], ...body };
    }
    if (path.includes("/assignments/")) {
      return { ...assignmentsFixture[0], ...body };
    }
    throw new Error(`Unexpected PATCH ${path}`);
  });
  const del = jest.fn(async () => undefined);
  const classesGet = jest.fn(async (path: string) => {
    if (path.startsWith("/classes/enrollment-requests/pending")) {
      return { canManage: true, items: pendingEnrollmentRequestsFixture };
    }
    throw new Error(`Unexpected classes GET ${path}`);
  });
  const classesPatch = jest.fn(
    async (path: string, body: Record<string, unknown>) => {
      if (path.startsWith("/classes/enrollment-requests/")) {
        const requestId = path.split("/")[3];
        const request = pendingEnrollmentRequestsFixture.find(
          (item) => item.id === requestId,
        );
        if (!request) throw new Error("Missing request");
        return {
          ...request,
          status: body.decision as PendingEnrollmentRequestDto["status"],
        };
      }
      throw new Error(`Unexpected classes PATCH ${path}`);
    },
  );
  const classesService = new ClassesApiService(
    { get: classesGet },
    {
      post: jest.fn(),
      put: jest.fn(),
      patch: classesPatch,
      delete: jest.fn(),
    },
  );
  const service = new DashboardApiService(
    { get },
    { post, put, patch, delete: del },
  );
  return {
    service,
    get,
    post,
    put,
    patch,
    del,
    classesService,
    classesGet,
    classesPatch,
  };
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

function renderPage(
  service: DashboardApiService,
  path = "/dashboard",
  isAdmin = false,
  classesService?: ClassesApiService,
) {
  return render(
    <MemoryRouter
      initialEntries={[path]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <AppConfigProvider>
        <DashboardPage
          service={service}
          classesService={classesService}
          isAdmin={isAdmin}
        />
      </AppConfigProvider>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  window.localStorage.clear();
  window.history.replaceState(null, "", "/dashboard");
});

it("renders the academic overview, course health, briefing, and insights", async () => {
  const { service, get } = setup();
  renderPage(service);

  expect(
    await screen.findByRole("heading", { name: "Dashboard" }),
  ).toBeVisible();
  expect(await screen.findByText("Welcome back, test-student.")).toBeVisible();
  expect(get).toHaveBeenCalledWith("/dashboard/overview");
  expect(screen.getByText("Algorithms")).toBeVisible();
  expect(screen.getByText("38%")).toBeVisible();
  expect(screen.getAllByText("At risk").length).toBeGreaterThan(0);
  expect(screen.getByText("Today’s briefing")).toBeVisible();
  expect(screen.getAllByText("Graph Sheet 1").length).toBeGreaterThan(0);
  expect(screen.getByText("This week at a glance")).toBeVisible();
  expect(screen.getByText("Recent activity")).toBeVisible();
  expect(screen.getByText("3-day study streak")).toBeVisible();
});

it("shows an error state and retries loading the overview", async () => {
  const { service } = setup({ rejectOverviewOnce: true });
  renderPage(service);

  expect(
    await screen.findByText("Could not load your dashboard right now."),
  ).toBeVisible();
  fireEvent.click(screen.getByRole("button", { name: "Try again" }));
  expect(await screen.findByText("Welcome back, test-student.")).toBeVisible();
});

it("renders Arabic strings and RTL direction", async () => {
  window.localStorage.setItem("rafiq-locale", "ar");
  const { service } = setup();
  renderPage(service);

  expect(
    await screen.findByRole("heading", { name: "لوحة التحكم" }),
  ).toBeVisible();
  expect(screen.getByRole("link", { name: "المخطط" })).toBeVisible();
  expect(screen.getByRole("main")).toHaveAttribute("dir", "rtl");
});

it("plans calendar events, filters types, and creates a personal task", async () => {
  const { service, get, post } = setup();
  renderPage(service);
  await screen.findByText("Welcome back, test-student.");

  fireEvent.click(screen.getByRole("link", { name: "Planner" }));
  const eventButton = await screen.findByRole("button", {
    name: /Algorithms Lecture/,
  });
  expect(eventButton).toBeVisible();

  fireEvent.click(eventButton);
  expect(screen.getByText("Event details")).toBeVisible();
  expect(screen.getByText("Hall A")).toBeVisible();

  const getCallsBefore = get.mock.calls.length;
  fireEvent.click(screen.getByRole("button", { name: "Exam" }));
  const calendarCall = await waitFor(() => {
    const found = get.mock.calls
      .slice(getCallsBefore)
      .reverse()
      .find(([path]) => String(path).startsWith("/dashboard/calendar"));
    expect(found).toBeTruthy();
    return found;
  });
  expect(calendarCall?.[0]).not.toContain("exam");

  fireEvent.change(screen.getByLabelText("Task title"), {
    target: { value: "Finish graph sheet" },
  });
  fireEvent.click(screen.getByRole("button", { name: "New task" }));
  await waitFor(() => {
    expect(post).toHaveBeenCalledWith(
      "/dashboard/tasks",
      expect.objectContaining({ title: "Finish graph sheet" }),
    );
  });
  expect(await screen.findByText("Task saved.")).toBeVisible();
});

it("shows deterministic recommendation explanations in the insights tab", async () => {
  const { service } = setup();
  renderPage(service);
  await screen.findByText("Welcome back, test-student.");

  fireEvent.click(screen.getByRole("link", { name: "Insights" }));
  expect(await screen.findByText("Deterministic insights")).toBeVisible();
  expect(
    screen.getByText(
      /These suggestions are generated from fixed, explainable rules/,
    ),
  ).toBeVisible();
  expect(screen.getAllByText("Why this appears:")).toHaveLength(2);
  expect(screen.getByText(/“Graph Sheet 1” is due in 1 day/)).toBeVisible();
  expect(screen.getByText("How health is calculated")).toBeVisible();
});

it("completes and deletes personal tasks from the planner", async () => {
  const { service, patch, del } = setup();
  renderPage(service);
  await screen.findByText("Welcome back, test-student.");
  fireEvent.click(screen.getByRole("link", { name: "Planner" }));

  const tasksSection = screen.getByRole("region", { name: "Personal tasks" });
  await within(tasksSection).findByText("Write notes");
  const taskItem = itemByText(tasksSection, "Write notes");
  fireEvent.click(within(taskItem).getByRole("button", { name: "Complete" }));
  await waitFor(() => {
    expect(patch).toHaveBeenCalledWith("/dashboard/tasks/task-1", {
      status: "done",
    });
  });

  fireEvent.click(within(taskItem).getByRole("button", { name: "Delete" }));
  await waitFor(() => {
    expect(del).toHaveBeenCalledWith("/dashboard/tasks/task-1");
  });
});

it("updates the weekly goal and manages study sessions", async () => {
  const { service, put, post, patch } = setup();
  renderPage(service);
  await screen.findByText("Welcome back, test-student.");

  fireEvent.change(
    screen.getByRole("spinbutton", { name: "Weekly goal (minutes)" }),
    {
      target: { value: "600" },
    },
  );
  fireEvent.click(screen.getByRole("button", { name: "Save goal" }));
  await waitFor(() => {
    expect(put).toHaveBeenCalledWith("/dashboard/study-goal", {
      weeklyMinutes: 600,
    });
  });
  expect(await screen.findByText("Weekly goal updated.")).toBeVisible();

  fireEvent.click(screen.getByRole("link", { name: "Planner" }));
  const sessionsSection = await screen.findByRole("region", {
    name: "Study sessions",
  });
  await within(sessionsSection).findByText("Graph practice");
  const sessionItem = itemByText(sessionsSection, "Graph practice");
  fireEvent.click(
    within(sessionItem).getByRole("button", { name: "Complete" }),
  );
  await waitFor(() => {
    expect(patch).toHaveBeenCalledWith("/dashboard/study-sessions/session-1", {
      status: "completed",
      actualMinutes: 60,
    });
  });

  fireEvent.change(within(sessionsSection).getByLabelText("Session title"), {
    target: { value: "Morning review" },
  });
  fireEvent.click(
    within(sessionsSection).getByRole("button", { name: "New session" }),
  );
  await waitFor(() => {
    expect(post).toHaveBeenCalledWith(
      "/dashboard/study-sessions",
      expect.objectContaining({ title: "Morning review", plannedMinutes: 30 }),
    );
  });
});

it("lets class admins manage schedules, events, assignments, and enrollment requests", async () => {
  const {
    service,
    post,
    patch,
    del,
    classesService,
    classesGet,
    classesPatch,
  } = setup();
  renderPage(service, "/dashboard?tab=manage", false, classesService);

  expect(
    await screen.findByRole("heading", { name: "Class planning" }),
  ).toBeVisible();
  await waitFor(() => {
    expect(screen.getByText("Algorithms Lecture")).toBeVisible();
  });
  expect(screen.getByText("Midterm Exam")).toBeVisible();
  expect(screen.getByText("Graph Sheet 1")).toBeVisible();

  const requestsSection = await screen.findByRole("region", {
    name: "Enrollment requests",
  });
  await waitFor(() => {
    expect(classesGet).toHaveBeenCalledWith(
      "/classes/enrollment-requests/pending?courseId=course-1",
    );
  });
  const saraItem = await waitFor(() => itemByText(requestsSection, "@sara"));
  expect(within(saraItem).getByText(/Group 2/)).toBeVisible();
  fireEvent.change(within(saraItem).getByLabelText("Rejection reason"), {
    target: { value: "Class is full" },
  });
  fireEvent.click(within(saraItem).getByRole("button", { name: "Reject" }));
  await waitFor(() => {
    expect(classesPatch).toHaveBeenCalledWith(
      "/classes/enrollment-requests/req-1",
      { decision: "rejected", rejectionReason: "Class is full" },
    );
  });
  expect(await screen.findByText("Rejected @sara’s request.")).toBeVisible();

  const omarItem = itemByText(requestsSection, "@omar");
  fireEvent.click(within(omarItem).getByRole("button", { name: "Approve" }));
  await waitFor(() => {
    expect(classesPatch).toHaveBeenCalledWith(
      "/classes/enrollment-requests/req-2",
      { decision: "approved" },
    );
  });
  expect(
    await screen.findByText("Approved @omar to join the class."),
  ).toBeVisible();

  fireEvent.change(screen.getByLabelText("Lecture title"), {
    target: { value: "Algorithms Weekly" },
  });
  const schedulesSection = screen.getByRole("region", {
    name: "Lecture schedules",
  });
  fireEvent.click(
    within(schedulesSection).getByRole("button", { name: "Add schedule" }),
  );
  await waitFor(() => {
    expect(post).toHaveBeenCalledWith(
      "/classes/course-1/lecture-schedules",
      expect.objectContaining({
        title: "Algorithms Weekly",
        dayOfWeek: 1,
        startTime: "09:00",
      }),
    );
  });

  fireEvent.change(screen.getByLabelText("Event title"), {
    target: { value: "Final Exam" },
  });
  const eventsSection = screen.getByRole("region", {
    name: "Class events",
  });
  fireEvent.click(
    within(eventsSection).getByRole("button", { name: "Publish event" }),
  );
  await waitFor(() => {
    expect(post).toHaveBeenCalledWith(
      "/classes/course-1/events",
      expect.objectContaining({ kind: "exam", title: "Final Exam" }),
    );
  });

  const scheduleItem = itemByText(schedulesSection, /Algorithms Lecture$/);
  fireEvent.click(within(scheduleItem).getByRole("button", { name: "Edit" }));
  fireEvent.change(screen.getByLabelText("Lecture title"), {
    target: { value: "Algorithms Lecture Updated" },
  });
  fireEvent.click(
    within(schedulesSection).getByRole("button", { name: "Update schedule" }),
  );
  await waitFor(() => {
    expect(patch).toHaveBeenCalledWith(
      "/classes/course-1/lecture-schedules/schedule-1",
      expect.objectContaining({ title: "Algorithms Lecture Updated" }),
    );
  });

  const assignmentsSection = screen.getByRole("region", {
    name: "Assignments",
  });
  const assignmentItem = itemByText(assignmentsSection, /Graph Sheet 1/);
  fireEvent.click(
    within(assignmentItem).getByRole("button", { name: "Delete" }),
  );
  await waitFor(() => {
    expect(del).toHaveBeenCalledWith("/classes/course-1/assignments/res-1");
  });
});

it("hides the class admin tab when the student manages no classes", async () => {
  const overview = {
    ...overviewFixture,
    courses: overviewFixture.courses.map((course) => ({
      ...course,
      canManage: false,
    })),
  };
  const { service } = setup({ overview });
  renderPage(service);
  await screen.findByText("Welcome back, test-student.");

  expect(screen.queryByRole("link", { name: "Class admin" })).toBeNull();
});

it("shows the admin dashboard toggle only for admin accounts", async () => {
  const student = setup();
  const view = renderPage(student.service);
  await screen.findByText("Welcome back, test-student.");
  expect(screen.queryByRole("link", { name: "Admin dashboard" })).toBeNull();
  view.unmount();

  const admin = setup();
  renderPage(admin.service, "/dashboard", true);
  await screen.findByText("Welcome back, test-student.");
  expect(screen.getByRole("link", { name: "Admin dashboard" })).toHaveAttribute(
    "href",
    "/admin",
  );
});
