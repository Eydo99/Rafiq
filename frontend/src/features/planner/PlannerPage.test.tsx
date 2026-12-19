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
import type { DashboardOverviewDto } from "../../models/interfaces/dashboard.dto";
import type {
  NoteBundleDto,
  PlannerCalendarResponseDto,
  PlannerEventDto,
} from "../../models/interfaces/planner.dto";
import { invalidateAllApiCaches } from "../../services/ApiCache";
import { DashboardApiService } from "../../services/DashboardApiService";
import { PlannerApiService } from "../../services/PlannerApiService";
import { PlannerPage } from "./PlannerPage.view";

function todayAt(hour: number, minute = 0): string {
  const d = new Date();
  d.setHours(hour, minute, 0, 0);
  return d.toISOString();
}

function todayDateStr(): string {
  const d = new Date();
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

const dbSectionEvent: PlannerEventDto = {
  id: `session:series-1:${todayDateStr()}`,
  occurrenceKey: `session:series-1:${todayDateStr()}`,
  layer: "college",
  type: "section",
  sessionType: "section",
  title: "Database Section",
  courseId: "course-db",
  courseName: "Database",
  courseCode: "CSE310",
  classId: "class-28",
  className: "CSED 28",
  timetableId: "tt-college",
  timetableName: "College",
  color: "#0f766e",
  instructor: "Eng. Sara",
  location: "Lab 3",
  room: "Lab 3",
  onlineUrl: null,
  startsAt: todayAt(10, 0),
  endsAt: todayAt(11, 30),
  originalDate: todayDateStr(),
  allDay: false,
  status: "scheduled",
  href: "/classes/course-db",
  resourceId: null,
  taskId: null,
  seriesId: "series-1",
  eventId: null,
  personalEventId: null,
  skipped: false,
  skipScope: null,
  skipReason: null,
  overrideId: null,
  movedAfterSkip: false,
  exceptionAction: null,
  exceptionReason: null,
  hasClassNote: true,
  hasMyNote: false,
  noteCount: 1,
  collisionGroupId: "clash-1",
  collisionSeverity: "hard",
  editable: false,
  flexibility: "fixed",
  allowOverlap: false,
  collisionPriority: 100,
};

const workShiftEvent: PlannerEventDto = {
  ...dbSectionEvent,
  id: `personal:ev-work:${todayDateStr()}`,
  occurrenceKey: `personal:ev-work:${todayDateStr()}`,
  layer: "personal",
  type: "personal",
  sessionType: null,
  title: "Part-time Shift",
  courseId: null,
  courseName: null,
  courseCode: null,
  classId: null,
  className: null,
  timetableId: "tt-work",
  timetableName: "Work",
  color: "#b45309",
  instructor: null,
  location: "Remote",
  startsAt: todayAt(10, 30),
  endsAt: todayAt(12, 0),
  seriesId: null,
  personalEventId: "ev-work",
  editable: true,
};

const calendarFixture: PlannerCalendarResponseDto = {
  events: [dbSectionEvent, workShiftEvent],
  collisions: [
    {
      id: `${dbSectionEvent.occurrenceKey}|${workShiftEvent.occurrenceKey}`,
      groupId: "clash-1",
      severity: "hard",
      reason: "Overlapping fixed commitments",
      keyA: dbSectionEvent.occurrenceKey,
      titleA: "Database Section",
      startsAtA: dbSectionEvent.startsAt,
      endsAtA: dbSectionEvent.endsAt!,
      layerA: "college",
      keyB: workShiftEvent.occurrenceKey,
      titleB: "Part-time Shift",
      startsAtB: workShiftEvent.startsAt,
      endsAtB: workShiftEvent.endsAt!,
      layerB: "personal",
      suggestedFreeStart: todayAt(14, 0),
      suggestedFreeEnd: todayAt(15, 30),
    },
  ],
  freeSlots: [
    {
      startsAt: todayAt(14, 0),
      endsAt: todayAt(16, 0),
      minutes: 120,
    },
  ],
  timetables: [
    {
      id: "tt-college",
      name: "College",
      color: "#0f766e",
      icon: "graduation-cap",
      kind: "college",
      system: true,
      visible: true,
      collisionPriority: 100,
      allowOverlap: false,
      defaultReminderMin: 15,
      icsPath: "/api/v1/planner/ics/tok1.ics",
      sortOrder: 0,
    },
    {
      id: "tt-study",
      name: "Study",
      color: "#1d4ed8",
      icon: "book",
      kind: "study",
      system: false,
      visible: true,
      collisionPriority: 50,
      allowOverlap: false,
      defaultReminderMin: 10,
      icsPath: "/api/v1/planner/ics/tok2.ics",
      sortOrder: 1,
    },
    {
      id: "tt-work",
      name: "Work",
      color: "#b45309",
      icon: "briefcase",
      kind: "work",
      system: false,
      visible: true,
      collisionPriority: 80,
      allowOverlap: false,
      defaultReminderMin: null,
      icsPath: "/api/v1/planner/ics/tok3.ics",
      sortOrder: 2,
    },
  ],
  settings: {
    weekStartDay: 6,
    dayStartHour: 8,
    dayEndHour: 20,
    travelBufferMin: 15,
    defaultView: "week",
    activeProfile: "full_week",
    profilesJson: "[]",
  },
};

const noteBundleFixture: NoteBundleDto = {
  classNotes: [
    {
      id: "n-class",
      authorId: "leader-1",
      authorName: "ahmed_leader",
      courseId: "course-db",
      visibility: "class",
      targetType: "series",
      targetId: "series-1",
      occurrenceDate: null,
      title: "Quiz on Normalization",
      contentHtml: "<p>Bring pen</p>",
      contentJson: "{}",
      plainText: "Bring pen",
      color: "amber",
      pinned: true,
      canEdit: false,
      updatedAt: todayAt(8),
    },
  ],
  myNotes: [],
  lastTimeNote: {
    id: "n-last",
    authorId: "me",
    authorName: "me",
    courseId: "course-db",
    visibility: "private",
    targetType: "occurrence",
    targetId: "series-1",
    occurrenceDate: "2026-12-11",
    title: "Stopped at 3NF slide 19",
    contentHtml: "",
    contentJson: "{}",
    plainText: "Stopped at 3NF slide 19",
    color: "default",
    pinned: false,
    canEdit: true,
    updatedAt: todayAt(8),
  },
};

const overviewFixture: DashboardOverviewDto = {
  displayName: "Youssef",
  courses: [
    {
      id: "course-db",
      name: "Database",
      code: "CSE310",
      status: "active",
      lecturesTotal: 5,
      lecturesOpened: 3,
      assignmentsTotal: 2,
      assignmentsDone: 1,
      progressPercent: 60,
      health: "on_track",
      canManage: true,
      nextDeadlineAt: null,
      nextDeadlineTitle: null,
    },
  ],
  recentActivity: [],
  study: {
    todayMinutes: 30,
    weekMinutes: 120,
    weeklyGoalMinutes: 300,
    streakDays: 2,
    activeDaysThisWeek: 3,
    sessionsThisWeek: 2,
    daily: [],
  },
  upcoming: [],
  weeklySummary: {
    studyMinutes: 120,
    previousStudyMinutes: 90,
    sessions: 2,
    tasksCompleted: 1,
    assignmentsSubmitted: 1,
    activityCount: 4,
  },
  briefing: {
    todayLectures: [],
    dueToday: [],
    upcomingDeadlines: [],
    plannedSessions: [],
  },
  recommendations: [],
};

function setupMocks() {
  const get = jest.fn(async (path: string) => {
    if (path === "/dashboard/overview") return overviewFixture;
    if (path === "/dashboard/courses") {
      return {
        items: overviewFixture.courses.map((c) => ({
          id: c.id,
          name: c.name,
          code: c.code,
          status: c.status,
          canManage: c.canManage,
        })),
      };
    }
    if (path.startsWith("/planner/calendar")) return calendarFixture;
    if (path.startsWith("/planner/notes/bundle")) return noteBundleFixture;
    if (path.startsWith("/planner/deadlines")) {
      return { overdue: [], today: [], thisWeek: [], later: [] };
    }
    if (path.startsWith("/planner/term-overview")) {
      return {
        items: [
          {
            weekNumber: 4,
            startsOn: "2026-12-19",
            endsOn: "2026-12-25",
            sessionsCount: 8,
            deadlinesCount: 3,
            examsCount: 2,
            holidayLabels: [],
            crunchWeek: true,
            loadLevel: "high",
          },
        ],
      };
    }
    if (path === "/academic-classes") return { items: [] };
    if (path.endsWith("/sessions")) return { items: [] };
    if (path.endsWith("/conflicts")) return { items: [] };
    return { items: [] };
  });

  const post = jest.fn(async () => ({ id: "created-1" }));
  const put = jest.fn(async (_p: string, body: object) => ({
    ...calendarFixture.settings,
    ...body,
  }));
  const patch = jest.fn(async () => ({ id: "updated-1" }));
  const del = jest.fn(async () => undefined);

  const plannerService = new PlannerApiService(
    { get },
    { post, put, patch, delete: del },
  );
  const dashboardService = new DashboardApiService(
    { get },
    { post, put, patch, delete: del },
  );

  return { plannerService, dashboardService, get, post, put, patch, del };
}

jest.setTimeout(15000);

beforeEach(() => {
  window.localStorage.clear();
  invalidateAllApiCaches();
});

it("renders the week time grid, clashes resolver, rich notes with last-time card, and private skip", async () => {
  const { plannerService, dashboardService, post } = setupMocks();
  render(
    <MemoryRouter
      initialEntries={["/planner"]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <AppConfigProvider>
        <PlannerPage
          plannerService={plannerService}
          dashboardService={dashboardService}
        />
      </AppConfigProvider>
    </MemoryRouter>,
  );

  expect(
    await screen.findByRole("heading", {
      name: "Smart Timetable & Study Layers",
    }),
  ).toBeVisible();

  // Overlapping events and clash pill appear
  const clashBtn = await screen.findByRole("button", {
    name: /1 clash in this view/,
  });
  expect(clashBtn).toBeVisible();
  fireEvent.click(clashBtn);
  expect(screen.getByText(/Database Section ↔ Part-time Shift/)).toBeVisible();
  fireEvent.click(screen.getByRole("button", { name: "Accept overlap" }));
  await waitFor(() => {
    expect(post).toHaveBeenCalledWith("/planner/collisions/ack", {
      keyA: dbSectionEvent.occurrenceKey,
      keyB: workShiftEvent.occurrenceKey,
    });
  });

  // Click Database Section on the grid -> opens inspector + Last Time card + Class note + Private skip
  const sectionBlock = screen.getByRole("button", {
    name: /Database Section/,
  });
  fireEvent.click(sectionBlock);

  expect(await screen.findByText("Quiz on Normalization")).toBeVisible();
  expect(screen.getByText("Stopped at 3NF slide 19")).toBeVisible();

  // Save a private checklist note
  fireEvent.change(screen.getByPlaceholderText(/Note headline/), {
    target: { value: "Review joins" },
  });
  fireEvent.change(screen.getByPlaceholderText(/Bring calculator/), {
    target: { value: "Solve Q4" },
  });
  fireEvent.click(screen.getByRole("button", { name: "+ Checklist item" }));
  fireEvent.click(screen.getByRole("button", { name: "Save note" }));

  await waitFor(() => {
    expect(post).toHaveBeenCalledWith(
      "/planner/notes",
      expect.objectContaining({
        title: "Review joins",
        visibility: "private",
      }),
    );
  });

  // Privately skip this occurrence
  fireEvent.click(screen.getByRole("button", { name: "Skip this date only" }));
  await waitFor(() => {
    expect(post).toHaveBeenCalledWith(
      `/planner/occurrences/${encodeURIComponent(
        dbSectionEvent.occurrenceKey,
      )}/override`,
      expect.objectContaining({ scope: "occurrence", action: "skip" }),
    );
  });
});

it("filters schedule groups while keeping clashes, expands day preview smoothly, and saves customizable personal/study blocks", async () => {
  const { plannerService, dashboardService, post } = setupMocks();
  render(
    <MemoryRouter
      initialEntries={["/planner"]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <AppConfigProvider>
        <PlannerPage
          plannerService={plannerService}
          dashboardService={dashboardService}
        />
      </AppConfigProvider>
    </MemoryRouter>,
  );

  await screen.findByRole("heading", {
    name: "Smart Timetable & Study Layers",
  });

  // Schedule Groups Deck filters schedules while keeping collision warnings visible
  const deck = screen.getByRole("navigation", { name: "Schedule groups" });
  fireEvent.click(
    within(deck).getByRole("button", { name: /Personal & Going Out/ }),
  );
  expect(
    screen.queryByRole("button", { name: /Database Section/ }),
  ).not.toBeInTheDocument();
  expect(screen.getByRole("button", { name: /Part-time Shift/ })).toBeVisible();
  expect(
    screen.getByRole("button", { name: /1 clash in this view/ }),
  ).toBeVisible();

  // Switch back to All Schedules and click today's day card to expand animated Day Preview
  fireEvent.click(within(deck).getByRole("button", { name: /All Schedules/ }));
  const stream = screen.getByLabelText("Week day stream");
  const todayCard =
    within(stream).getAllByRole("button")[
      within(stream)
        .getAllByRole("button")
        .findIndex((b) => b.textContent?.includes(String(new Date().getDate())))
    ];
  fireEvent.click(todayCard);

  const dayPreview = await screen.findByRole("region", {
    name: /Day preview for/,
  });
  expect(dayPreview).toBeVisible();

  // Launch customizable Personal / Going Out card studio directly from expanded Day Preview
  fireEvent.click(
    within(dayPreview).getByRole("button", { name: "+ Personal / Going Out" }),
  );

  // Pick a quick template, 2h duration preset, custom purple color swatch, notes, and save
  fireEvent.click(screen.getByRole("button", { name: "Going Out" }));
  fireEvent.click(screen.getByRole("button", { name: "2h" }));
  fireEvent.click(screen.getByRole("button", { name: "Color #7c3aed" }));
  fireEvent.change(
    screen.getByPlaceholderText(/Add custom goals, links, or personal details/),
    { target: { value: "Dinner & coffee downtown" } },
  );
  fireEvent.click(screen.getByRole("button", { name: "Add to timetable" }));

  await waitFor(() => {
    expect(post).toHaveBeenCalledWith(
      "/planner/events",
      expect.objectContaining({
        title: "Going Out",
        color: "#7c3aed",
        notes: "Dinner & coffee downtown",
      }),
    );
  });
});

it("supports Arabic RTL, Term crunch-week view, and Leader Timetable Studio", async () => {
  window.localStorage.setItem("rafiq-locale", "ar");
  const { plannerService, dashboardService } = setupMocks();
  render(
    <MemoryRouter
      initialEntries={["/planner"]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <AppConfigProvider>
        <PlannerPage
          plannerService={plannerService}
          dashboardService={dashboardService}
        />
      </AppConfigProvider>
    </MemoryRouter>,
  );

  expect(
    await screen.findByRole("heading", {
      name: "الجدول الذكي وطبقات المذاكرة",
    }),
  ).toBeVisible();
  expect(screen.getByRole("main")).toHaveAttribute("dir", "rtl");

  // Switch to Term overview
  fireEvent.click(screen.getByRole("button", { name: "الفصل" }));
  expect(await screen.findByText(/أسبوع ضغط/)).toBeVisible();

  // Open Leader Timetable Studio
  fireEvent.click(
    await screen.findByRole("button", { name: /استوديو جدول قائد الدفعة/ }),
  );
  expect(
    await screen.findByRole("heading", {
      name: "أتمتة جدول الدفعة لقائد الدفعة",
    }),
  ).toBeVisible();
});
