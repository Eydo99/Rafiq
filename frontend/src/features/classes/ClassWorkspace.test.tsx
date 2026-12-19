/// <reference types="jest" />
import "@testing-library/jest-dom";
import { fireEvent, render, screen, within } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { AppConfigProvider } from "../../controllers/AppConfigContext";
import type { ClassDetailDto } from "../../models/interfaces/classes.dto";
import { ClassesApiService } from "../../services/ClassesApiService";
import { ResourcesApiService } from "../../services/ResourcesApiService";
import { projectsApi } from "../projects/services/projectsApi";
import { ClassWorkspace } from "./ClassWorkspace.view";

const sampleDetail: ClassDetailDto = {
  course: {
    id: "course-1",
    name: "Algorithms",
    code: "CSE301",
    academicLevel: 3,
    bylawsYear: 2023,
    semester: "Fall",
    academicYear: "2026/2027",
    status: "active",
    description: "Design and analysis of core algorithms.",
    lecturerName: "Dr. Nadia Hassan",
    teachingAssistants: ["Eng. Omar", "Eng. Salma"],
    groupNumber: 2,
    isPinned: false,
    resourceCount: 3,
    latestUpdate: null,
    nextDeadline: null,
  },
  createdAt: "2026-09-01T08:00:00Z",
  admins: [{ userId: "a1", username: "leader_1", roleLabel: "Class Leader" }],
  announcements: [
    {
      id: "ann-1",
      title: "Midterm Room",
      body: "Hall B at 10:00 AM",
      isImportant: true,
      authorName: "leader_1",
      createdAt: "2026-10-01T10:00:00Z",
    },
  ],
  recentActivity: [
    {
      id: "act-1",
      resourceId: "res-1",
      kind: "lecture",
      title: "Lecture 5 — Greedy Algorithms",
      change: "new",
      resourceUrl: "https://example.test/lec5.pdf",
      occurredAt: "2026-10-02T12:00:00Z",
    },
  ],
  upcomingEvents: [
    {
      id: "ev-1",
      kind: "sheet",
      title: "Sheet 3",
      dueAt: "2026-12-22T20:00:00Z",
      resourceUrl: "https://example.test/sheet3.pdf",
      submissionUrl: null,
      submissionStatus: "unsubmitted",
    },
  ],
};

function renderWorkspace(
  initialPath: string,
  classesService: ClassesApiService,
  resourcesService = new ResourcesApiService({ get: jest.fn() }),
) {
  return render(
    <MemoryRouter
      initialEntries={[initialPath]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <AppConfigProvider>
        <Routes>
          <Route
            path="/classes/:courseId"
            element={
              <ClassWorkspace
                classesService={classesService}
                resourcesService={resourcesService}
              />
            }
          />
          <Route path="/classes" element={<div>Classes index</div>} />
        </Routes>
      </AppConfigProvider>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  window.localStorage.clear();
});

afterEach(() => jest.restoreAllMocks());

it("renders Overview with course description, teaching team, admins, announcements, activity, and events", async () => {
  const get = jest.fn().mockResolvedValue(sampleDetail);
  renderWorkspace("/classes/course-1", new ClassesApiService({ get }));

  expect(
    await screen.findByRole("heading", { name: "Algorithms" }),
  ).toBeVisible();
  expect(
    screen.getByText("Design and analysis of core algorithms."),
  ).toBeVisible();
  expect(screen.getByText("Dr. Nadia Hassan")).toBeVisible();
  expect(screen.getByText("Eng. Omar, Eng. Salma")).toBeVisible();
  expect(screen.getByText("leader_1")).toBeVisible();
  expect(screen.getByText("Class Leader")).toBeVisible();
  expect(screen.getByText("Midterm Room")).toBeVisible();
  expect(screen.getByText("Lecture 5 — Greedy Algorithms")).toBeVisible();
  expect(screen.getByText("Sheet 3")).toBeVisible();
  expect(get).toHaveBeenCalledWith("/classes/course-1");
});

it("loads and displays projects for the current class in place", async () => {
  const list = jest.spyOn(projectsApi, "list").mockResolvedValue([
    {
      id: "project-1",
      title: "Algorithms report",
      description: null,
      courseId: "course-1",
      status: "ACTIVE",
      dueDate: null,
      totalTasks: 2,
      doneTasks: 1,
      docCount: 0,
      collaborators: [],
    },
  ]);
  const get = jest.fn().mockResolvedValue(sampleDetail);
  renderWorkspace("/classes/course-1", new ClassesApiService({ get }));

  const projectsTab = await screen.findByRole("link", { name: "Projects" });
  expect(list).not.toHaveBeenCalled();

  fireEvent.click(projectsTab);

  expect(
    await screen.findByRole("link", { name: /Algorithms report/ }),
  ).toHaveAttribute("href", "/projects/project-1");
  expect(projectsTab).toHaveAttribute("aria-current", "page");
  expect(projectsTab).toHaveAttribute("href", "/classes/course-1?tab=projects");
  expect(list).toHaveBeenCalledWith({
    courseId: "course-1",
    search: "",
    sort: "recent",
  });
  expect(screen.queryByText("Teaching team & class admins")).toBeNull();
});

it("creates a project for the current class and refreshes the Projects tab", async () => {
  Object.defineProperty(HTMLDialogElement.prototype, "showModal", {
    configurable: true,
    value(this: HTMLDialogElement) {
      this.open = true;
    },
  });
  const created = {
    id: "project-new",
    title: "Algorithms project",
    description: null,
    courseId: "course-1",
    status: "ACTIVE" as const,
    dueDate: null,
    totalTasks: 0,
    doneTasks: 0,
    docCount: 0,
    collaborators: [],
  };
  const list = jest
    .spyOn(projectsApi, "list")
    .mockResolvedValueOnce([])
    .mockResolvedValue([created]);
  const create = jest.spyOn(projectsApi, "create").mockResolvedValue(created);
  const get = jest.fn().mockResolvedValue(sampleDetail);
  renderWorkspace(
    "/classes/course-1?tab=projects",
    new ClassesApiService({ get }),
  );

  await screen.findByText("You don’t have any projects for this class yet.");
  fireEvent.click(screen.getByRole("button", { name: "+ New project" }));
  const dialog = within(screen.getByRole("dialog", { name: "New project" }));
  expect(dialog.getByLabelText("Course")).toHaveValue("course-1");
  fireEvent.change(dialog.getByLabelText("Title"), {
    target: { value: created.title },
  });
  fireEvent.click(dialog.getByRole("button", { name: "Create project" }));

  expect(
    await screen.findByRole("link", { name: /Algorithms project/ }),
  ).toHaveAttribute("href", "/projects/project-new");
  expect(create).toHaveBeenCalledWith({
    courseId: "course-1",
    title: created.title,
    description: null,
    dueDate: null,
  });
  expect(list).toHaveBeenCalledTimes(2);
  expect(screen.getByRole("link", { name: "Projects" })).toHaveAttribute(
    "aria-current",
    "page",
  );
  expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
});

it("defaults to Lectures without a search bar and switches between Lectures, Sheets, Assignments, Exams, and References", async () => {
  const classesGet = jest.fn().mockResolvedValue(sampleDetail);
  const resourcesGet = jest.fn().mockImplementation((path: string) => {
    if (path === "/resources/lectures?courseId=course-1") {
      return Promise.resolve({
        items: [
          {
            id: "res-1",
            kind: "lecture",
            title: "Lecture 5 — Greedy Algorithms",
            courseName: "Algorithms",
            resourceUrl: "https://example.test/lec5.pdf",
          },
        ],
      });
    }
    if (path === "/resources/sheets-labs?kind=sheet&courseId=course-1") {
      return Promise.resolve({
        items: [
          {
            id: "ev-1",
            kind: "sheet",
            title: "Sheet 3",
            courseName: "Algorithms",
            dueAt: "2026-12-22T20:00:00Z",
            resourceUrl: "https://example.test/sheet3.pdf",
            submissionUrl: null,
            submissionStatus: "unsubmitted",
            submittedAt: null,
          },
        ],
      });
    }
    if (path === "/resources/sheets-labs?courseId=course-1") {
      return Promise.resolve({
        items: [
          {
            id: "lab-1",
            kind: "lab",
            title: "Lab 2 — Shortest Paths",
            courseName: "Algorithms",
            dueAt: "2026-12-24T20:00:00Z",
            resourceUrl: "https://example.test/lab2.pdf",
            submissionUrl: null,
            submissionStatus: "submitted",
            submittedAt: "2026-12-18T10:00:00Z",
          },
        ],
      });
    }
    if (path === "/resources/materials?courseId=course-1") {
      return Promise.resolve({
        items: [
          {
            id: "exam-1",
            kind: "exam",
            title: "Midterm Practice Exam",
            courseName: "Algorithms",
            resourceUrl: "https://example.test/midterm.pdf",
          },
          {
            id: "paper-1",
            kind: "past-paper",
            title: "Final 2025 Past Paper",
            courseName: "Algorithms",
            resourceUrl: "https://example.test/final2025.pdf",
          },
          {
            id: "ref-1",
            kind: "reference",
            title: "CLRS Chapter 16",
            courseName: "Algorithms",
            resourceUrl: "https://example.test/clrs16.pdf",
          },
        ],
      });
    }
    return Promise.reject(new Error(`Unexpected request: ${path}`));
  });

  renderWorkspace(
    "/classes/course-1?tab=resources",
    new ClassesApiService({ get: classesGet }),
    new ResourcesApiService({ get: resourcesGet }),
  );

  expect(
    await screen.findByText("Lecture 5 — Greedy Algorithms"),
  ).toBeVisible();
  expect(resourcesGet).toHaveBeenCalledWith(
    "/resources/lectures?courseId=course-1",
  );
  expect(screen.getByRole("button", { name: "Lectures" })).toHaveAttribute(
    "aria-pressed",
    "true",
  );
  expect(screen.queryByRole("searchbox")).toBeNull();
  expect(screen.queryByLabelText("Resource type")).toBeNull();

  fireEvent.click(screen.getByRole("button", { name: "Sheets" }));
  expect(await screen.findByText("Sheet 3")).toBeVisible();
  expect(resourcesGet).toHaveBeenCalledWith(
    "/resources/sheets-labs?kind=sheet&courseId=course-1",
  );

  fireEvent.click(screen.getByRole("button", { name: "Assignments" }));
  expect(await screen.findByText("Lab 2 — Shortest Paths")).toBeVisible();
  expect(resourcesGet).toHaveBeenCalledWith(
    "/resources/sheets-labs?courseId=course-1",
  );

  fireEvent.click(screen.getByRole("button", { name: "Exams" }));
  expect(await screen.findByText("Midterm Practice Exam")).toBeVisible();
  expect(screen.getByText("Final 2025 Past Paper")).toBeVisible();
  expect(screen.queryByText("CLRS Chapter 16")).toBeNull();

  fireEvent.click(screen.getByRole("button", { name: "References" }));
  expect(await screen.findByText("CLRS Chapter 16")).toBeVisible();
  expect(screen.queryByText("Midterm Practice Exam")).toBeNull();
});

it("renders the About tab with academic and instructional details", async () => {
  const get = jest.fn().mockResolvedValue(sampleDetail);
  renderWorkspace(
    "/classes/course-1?tab=about",
    new ClassesApiService({ get }),
  );

  expect(
    await screen.findByRole("heading", { name: "Academic information" }),
  ).toBeVisible();
  expect(screen.getAllByText("CSE301").length).toBeGreaterThanOrEqual(1);
  expect(screen.getByText("Fall")).toBeVisible();
  expect(screen.getByText("2026/2027")).toBeVisible();
  expect(screen.getByText("Level 3")).toBeVisible();
  expect(screen.getByText("2023")).toBeVisible();
  expect(screen.getByText("Group 2")).toBeVisible();
  expect(screen.getByText("3 resources")).toBeVisible();
});

it("shows an error state when the course is inaccessible or missing", async () => {
  const get = jest.fn().mockRejectedValue(new Error("Not found"));
  renderWorkspace("/classes/unknown", new ClassesApiService({ get }));

  expect(await screen.findByRole("alert")).toHaveTextContent(
    /could not be found or you are not enrolled/i,
  );
});
