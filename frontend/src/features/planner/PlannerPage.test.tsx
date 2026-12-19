/// <reference types="jest" />
import "@testing-library/jest-dom";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { AppConfigProvider } from "../../controllers/AppConfigContext";
import type { DashboardOverviewDto } from "../../models/interfaces/dashboard.dto";
import type {
  NoteBundleDto,
  PlannerCalendarResponseDto,
  PlannerEventDto,
} from "../../models/interfaces/planner.dto";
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
  collisionGroupId: null,
  collisionSeverity: null,
  editable: false,
  flexibility: "fixed",
  allowOverlap: false,
  collisionPriority: 100,
};

const calendarFixture: PlannerCalendarResponseDto = {
  events: [dbSectionEvent],
  collisions: [],
  freeSlots: [],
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
    if (path.startsWith("/planner/calendar")) return calendarFixture;
    if (path.startsWith("/planner/notes/bundle")) return noteBundleFixture;
    if (path.startsWith("/planner/notes")) {
      return { items: noteBundleFixture.classNotes };
    }
    if (path.startsWith("/planner/deadlines")) {
      return { overdue: [], today: [], thisWeek: [], later: [] };
    }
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

beforeEach(() => {
  window.localStorage.clear();
});

it("renders timetables sidebar, private skip, rich notes, and custom timetable creation", async () => {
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

  // Create a custom timetable from the sidebar
  fireEvent.click(
    await screen.findByRole("button", { name: "+ New timetable" }),
  );
  fireEvent.change(screen.getByPlaceholderText(/Timetable name/), {
    target: { value: "Gym" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Save" }));
  await waitFor(() => {
    expect(post).toHaveBeenCalledWith(
      "/planner/timetables",
      expect.objectContaining({ name: "Gym", kind: "custom" }),
    );
  });

  // Open Database Section -> rich notes + private skip
  fireEvent.click(screen.getByRole("button", { name: /Database Section/ }));
  expect(await screen.findByText("Quiz on Normalization")).toBeVisible();
  expect(screen.getByText("Stopped at 3NF slide 19")).toBeVisible();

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

it("supports Arabic RTL and Leader Timetable Studio", async () => {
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
});
