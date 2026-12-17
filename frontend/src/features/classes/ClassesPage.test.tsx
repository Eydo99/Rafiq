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

  renderPage(new ClassesApiService({ get }, { post, patch }));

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
