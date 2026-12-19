/// <reference types="jest" />
import "@testing-library/jest-dom";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { AppConfigProvider } from "../../controllers/AppConfigContext";
import type { ClassCardDto } from "../../models/interfaces/classes.dto";
import { ClassesApiService } from "../../services/ClassesApiService";
import { ClassesPage } from "./ClassesPage.view";

const algoCourse: ClassCardDto = {
  id: "course-1",
  name: "Algorithms",
  code: "CSE301",
  academicLevel: 3,
  bylawsYear: 2023,
  semester: "Fall",
  academicYear: "2026/2027",
  status: "active",
  description: "Graph algorithms and dynamic programming.",
  lecturerName: "Dr. Nadia Hassan",
  teachingAssistants: ["Eng. Omar", "Eng. Salma"],
  groupNumber: 2,
  isPinned: true,
  resourceCount: 4,
  latestUpdate: {
    id: "ann-1",
    kind: "announcement",
    title: "Midterm hall posted",
    detail: "Hall B",
    isImportant: true,
    occurredAt: "2026-12-15T10:00:00Z",
  },
  nextDeadline: null,
};

const osCourse: ClassCardDto = {
  id: "course-2",
  name: "Operating Systems",
  code: "CSE312",
  academicLevel: 3,
  bylawsYear: 2023,
  semester: "Spring",
  academicYear: "2026/2027",
  status: "upcoming",
  description: null,
  lecturerName: "Dr. Karim Mansour",
  teachingAssistants: ["Eng. Huda"],
  groupNumber: 1,
  isPinned: false,
  resourceCount: 2,
  latestUpdate: null,
  nextDeadline: null,
};

function renderPage(service: ClassesApiService) {
  return render(
    <MemoryRouter
      initialEntries={["/classes"]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <AppConfigProvider>
        <ClassesPage service={service} />
      </AppConfigProvider>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  window.localStorage.clear();
});

it("renders enrolled course cards with code, staff, status, and updates", async () => {
  const get = jest.fn().mockResolvedValue({ items: [algoCourse, osCourse] });
  renderPage(new ClassesApiService({ get }));

  expect(await screen.findByText("Algorithms")).toBeVisible();
  expect(screen.getByText("CSE301")).toBeVisible();
  expect(screen.getByText("Dr. Nadia Hassan")).toBeVisible();
  expect(screen.getByText("Eng. Omar, Eng. Salma")).toBeVisible();
  expect(screen.getByText("Midterm hall posted")).toBeVisible();
  expect(screen.getByText("Operating Systems")).toBeVisible();
  expect(get).toHaveBeenCalledWith("/classes");
});

it("filters courses by search, status, and pinned state", async () => {
  const get = jest.fn().mockResolvedValue({ items: [algoCourse, osCourse] });
  renderPage(new ClassesApiService({ get }));

  await screen.findByText("Algorithms");

  fireEvent.change(screen.getByRole("searchbox"), {
    target: { value: "Karim" },
  });
  expect(screen.queryByText("Algorithms")).toBeNull();
  expect(screen.getByText("Operating Systems")).toBeVisible();

  fireEvent.click(screen.getByRole("button", { name: "Clear filters" }));
  expect(screen.getByText("Algorithms")).toBeVisible();

  fireEvent.click(screen.getByRole("button", { name: "Pinned only" }));
  expect(screen.getByText("Algorithms")).toBeVisible();
  expect(screen.queryByText("Operating Systems")).toBeNull();
});

it("toggles pinned courses via the API and rolls back on error", async () => {
  const get = jest.fn().mockResolvedValue({ items: [osCourse] });
  const patch = jest
    .fn()
    .mockResolvedValueOnce({ courseId: "course-2", isPinned: true })
    .mockRejectedValueOnce(new Error("Network error"));
  const post = jest.fn();
  const put = jest.fn();
  const del = jest.fn();

  renderPage(new ClassesApiService({ get }, { post, put, patch, delete: del }));

  const pinButton = await screen.findByRole("button", {
    name: "Pin course: Operating Systems",
  });
  expect(pinButton).toHaveAttribute("aria-pressed", "false");

  fireEvent.click(pinButton);
  await waitFor(() => {
    expect(patch).toHaveBeenCalledWith("/classes/course-2/pin", {
      pinned: true,
    });
  });
  const unpinButton = screen.getByRole("button", {
    name: "Unpin course: Operating Systems",
  });
  expect(unpinButton).toHaveAttribute("aria-pressed", "true");
  await waitFor(() => expect(unpinButton).toBeEnabled());

  fireEvent.click(unpinButton);
  expect(await screen.findByRole("alert")).toHaveTextContent(
    /could not update pinned state/i,
  );
  expect(
    screen.getByRole("button", { name: "Unpin course: Operating Systems" }),
  ).toHaveAttribute("aria-pressed", "true");
});

it("renders empty and error states cleanly and supports Arabic RTL", async () => {
  window.localStorage.setItem("rafiq-locale", "ar");
  const get = jest
    .fn()
    .mockRejectedValueOnce(new Error("Offline"))
    .mockResolvedValueOnce({ items: [] });

  renderPage(new ClassesApiService({ get }));

  const main = screen.getByRole("main");
  expect(main).toHaveAttribute("dir", "rtl");
  expect(await screen.findByRole("alert")).toHaveTextContent(
    "تعذّر تحميل الصفوف الدراسية الآن.",
  );

  fireEvent.click(screen.getByRole("button", { name: "إعادة المحاولة" }));
  expect(await screen.findByText("لست مسجلاً في أي مقررات بعد.")).toBeVisible();
});

it("lets a student request to join a class from the top-right Enroll in classes button", async () => {
  const get = jest.fn().mockImplementation((path: string) => {
    if (path === "/classes") {
      return Promise.resolve({ items: [algoCourse] });
    }
    if (path === "/classes/catalog") {
      return Promise.resolve({
        items: [
          {
            ...algoCourse,
            enrollmentStatus: "enrolled",
            requestId: null,
            requestedAt: null,
            rejectionReason: null,
          },
          {
            ...osCourse,
            enrollmentStatus: "none",
            requestId: null,
            requestedAt: null,
            rejectionReason: null,
          },
        ],
      });
    }
    if (path === "/classes/enrollment-requests/pending") {
      return Promise.resolve({ canManage: false, items: [] });
    }
    return Promise.reject(new Error(`Unexpected GET ${path}`));
  });
  const post = jest.fn().mockResolvedValue({
    id: "req-1",
    courseId: "course-2",
    courseName: "Operating Systems",
    courseCode: "CSE312",
    status: "pending",
    note: null,
    rejectionReason: null,
    createdAt: "2026-12-17T20:00:00Z",
  });
  const del = jest.fn().mockResolvedValue(undefined);

  renderPage(
    new ClassesApiService(
      { get },
      { post, put: jest.fn(), patch: jest.fn(), delete: del },
    ),
  );

  await screen.findByText("Algorithms");

  const enrollButton = screen.getByRole("button", {
    name: "Enroll in classes",
  });
  fireEvent.click(enrollButton);

  expect(
    await screen.findByRole("dialog", { name: "Enroll in classes" }),
  ).toBeVisible();
  expect(screen.getByText("Enrolled")).toBeVisible();

  fireEvent.click(screen.getByRole("button", { name: "Request to join" }));

  await waitFor(() => {
    expect(post).toHaveBeenCalledWith(
      "/classes/course-2/enrollment-requests",
      {},
    );
  });
  expect(
    screen.getAllByText("Awaiting admin approval").length,
  ).toBeGreaterThanOrEqual(1);

  fireEvent.click(screen.getAllByRole("button", { name: "Cancel request" })[0]);
  await waitFor(() => {
    expect(del).toHaveBeenCalledWith("/classes/enrollment-requests/req-1");
  });
});

it("lets a class admin approve a pending enrollment request", async () => {
  let approved = false;
  const get = jest.fn().mockImplementation((path: string) => {
    if (path === "/classes") {
      return Promise.resolve({
        items: approved ? [algoCourse, osCourse] : [algoCourse],
      });
    }
    if (path === "/classes/catalog") {
      return Promise.resolve({ items: [] });
    }
    if (path === "/classes/enrollment-requests/pending") {
      return Promise.resolve({
        canManage: true,
        items: approved
          ? []
          : [
              {
                id: "req-99",
                courseId: "course-2",
                courseName: "Operating Systems",
                courseCode: "CSE312",
                userId: "u-5",
                username: "sara_student",
                status: "pending",
                note: null,
                createdAt: "2026-12-17T20:00:00Z",
              },
            ],
      });
    }
    return Promise.reject(new Error(`Unexpected GET ${path}`));
  });
  const patch = jest.fn().mockImplementation(() => {
    approved = true;
    return Promise.resolve({
      id: "req-99",
      courseId: "course-2",
      courseName: "Operating Systems",
      courseCode: "CSE312",
      userId: "u-5",
      username: "sara_student",
      status: "approved",
      note: null,
      createdAt: "2026-12-17T20:00:00Z",
    });
  });

  renderPage(
    new ClassesApiService(
      { get },
      { post: jest.fn(), put: jest.fn(), patch, delete: jest.fn() },
    ),
  );

  expect(await screen.findByText("Requested by sara_student")).toBeVisible();
  fireEvent.click(screen.getByRole("button", { name: "Approve" }));

  await waitFor(() => {
    expect(patch).toHaveBeenCalledWith("/classes/enrollment-requests/req-99", {
      decision: "approved",
    });
  });
  await waitFor(() => {
    expect(
      screen.queryByText("Requested by sara_student"),
    ).not.toBeInTheDocument();
  });
  expect(await screen.findByText("Operating Systems")).toBeVisible();
});
