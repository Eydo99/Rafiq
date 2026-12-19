/// <reference types="jest" />
import "@testing-library/jest-dom";
import { act, fireEvent, render, screen, within } from "@testing-library/react";
import App from "./App";
import { projectsApi } from "./features/projects/services/projectsApi";
import { AdminApiService } from "./services/AdminApiService";
import { AuthSessionService } from "./services/AuthSessionService";
import { DashboardApiService } from "./services/DashboardApiService";
import { ApiNetworkError } from "./services/HttpClient";
import { ResourcesApiService } from "./services/ResourcesApiService";

jest.mock("./features/projects/hooks/useProjectEvents", () => ({
  ...jest.requireActual("./features/projects/hooks/useProjectEvents"),
  useProjectSocket: () => false,
}));

beforeEach(() => {
  window.localStorage.clear();
  jest.spyOn(projectsApi, "listInvitations").mockResolvedValue([]);
  jest.spyOn(window, "scrollTo").mockImplementation(() => {});
  jest
    .spyOn(AuthSessionService.prototype, "getSession")
    .mockRejectedValue(
      new ApiNetworkError("Sign-in required", 401, "/session"),
    );
  jest
    .spyOn(DashboardApiService.prototype, "getOverview")
    .mockRejectedValue(
      new ApiNetworkError("Sign-in required", 401, "/dashboard/overview"),
    );
});

afterEach(() => jest.restoreAllMocks());

async function renderApp() {
  const view = render(<App />);
  await act(async () => {
    await Promise.resolve();
    await Promise.resolve();
  });
  return view;
}

it("hides workspace links before sign-in and keeps account paths", async () => {
  window.history.replaceState(null, "", "/");
  await renderApp();
  const navigation = screen.getByRole("navigation", {
    name: "Main navigation",
  });

  expect(
    within(navigation).queryByRole("link", { name: "Resources" }),
  ).toBeNull();
  expect(within(navigation).queryByRole("link", { name: "Study" })).toBeNull();
  expect(
    within(navigation).getByRole("link", { name: "Log in" }),
  ).toHaveAttribute("href", "/login");
  expect(
    within(navigation).getByRole("link", { name: "Sign up" }),
  ).toHaveAttribute("href", "/signup");
  expect(await screen.findByRole("link", { name: "Features" })).toHaveAttribute(
    "href",
    "/#features",
  );
});

const signedIn = {
  userId: "student",
  username: "student",
  roleCodes: ["STUDENT"],
};

it("shows workspace navigation on a signed-in Study deep link", async () => {
  jest
    .spyOn(AuthSessionService.prototype, "getSession")
    .mockResolvedValue(signedIn);
  const load = jest.spyOn(ResourcesApiService.prototype, "getSheetsAndLabs");
  load.mockResolvedValueOnce({ items: [] });
  window.history.replaceState(null, "", "/resources/?tab=sheets");
  await renderApp();
  const navigation = screen.getByRole("navigation", {
    name: "Main navigation",
  });

  expect(
    await within(navigation).findByRole("link", { name: "Study" }),
  ).toHaveAttribute("aria-current", "page");
  expect(
    within(navigation)
      .getAllByRole("link")
      .slice(1)
      .map((link) => link.textContent),
  ).toEqual([
    "Home",
    "Dashboard",
    "Study",
    "Chat",
    "Classes",
    "Projects",
    "Account",
  ]);
  expect(within(navigation).queryByRole("link", { name: "Log in" })).toBeNull();
  expect(
    await screen.findByRole("heading", { name: "Sheets & Labs" }),
  ).toBeVisible();
  expect(await screen.findByText("You’re all caught up.")).toBeVisible();
  load.mockRestore();
});

it.each([
  ["/login", "Pick up where you left off.", true],
  ["/signup", "Make room for better study days.", true],
  ["/resources-old", "Page not found", false],
])("routes %s to its expected screen", async (path, title, authPage) => {
  window.history.replaceState(null, "", path);
  await renderApp();

  expect(await screen.findByRole("heading", { name: title })).toBeVisible();
  const navigation = screen.queryByRole("navigation", {
    name: "Main navigation",
  });
  expect(navigation === null).toBe(authPage);
});

it("navigates through pages and resource tabs without remounting the shared navbar", async () => {
  jest
    .spyOn(AuthSessionService.prototype, "getSession")
    .mockResolvedValue(signedIn);
  window.history.replaceState(null, "", "/");
  jest.spyOn(ResourcesApiService.prototype, "getOverview").mockResolvedValue({
    displayName: null,
    continuing: [],
    dueSoon: [],
    classActivity: [],
  });
  jest
    .spyOn(ResourcesApiService.prototype, "getSavedLibrary")
    .mockResolvedValue({ folders: [], items: [] });
  await renderApp();
  const nav = screen.getByRole("navigation", { name: "Main navigation" });

  fireEvent.click(await within(nav).findByRole("link", { name: "Study" }));
  expect(
    await screen.findByRole("heading", { name: "Due soon" }),
  ).toBeVisible();
  expect(window.location.pathname).toBe("/resources");

  fireEvent.click(screen.getByRole("link", { name: "Saved" }));
  expect(await screen.findByText("No saved resources yet.")).toBeVisible();
  expect(window.location.search).toBe("?tab=saved");

  fireEvent.click(within(nav).getByRole("link", { name: "Dashboard" }));
  expect(
    await screen.findByRole("heading", { name: "Dashboard" }),
  ).toBeVisible();
  expect(window.location.pathname).toBe("/dashboard");
  fireEvent.click(within(nav).getByRole("link", { name: "Home" }));
  expect(
    await within(nav).findByRole("link", { name: "Home", current: "page" }),
  ).toBeVisible();
  expect(window.location.pathname).toBe("/");
  expect(screen.getByRole("navigation", { name: "Main navigation" })).toBe(nav);
});

it("lets an admin switch between the admin console and the student dashboard", async () => {
  jest.spyOn(AuthSessionService.prototype, "getSession").mockResolvedValue({
    userId: "admin-1",
    username: "sara",
    roleCodes: ["ADMIN", "STUDENT"],
  });
  jest.spyOn(AdminApiService.prototype, "getOverview").mockResolvedValue({
    metrics: {
      totalUsers: 0,
      adminCount: 0,
      mfaEnabledUsers: 0,
      totalCourses: 0,
      activeCourses: 0,
      pendingEnrollmentRequests: 0,
      totalResources: 0,
      unreleasedResources: 0,
      cachedPdfCount: 0,
      cachedPdfBytes: 0,
      openChatReports: 0,
      activeChatMutes: 0,
      lockedChatRooms: 0,
      studyMinutesLast7Days: 0,
    },
    recentAuditLogs: [],
  });
  window.history.replaceState(null, "", "/admin");
  await renderApp();

  expect(
    await screen.findByRole("heading", { name: "Admin console" }),
  ).toBeVisible();
  fireEvent.click(screen.getByRole("link", { name: "Student dashboard" }));

  expect(
    await screen.findByRole("heading", { name: "Dashboard" }),
  ).toBeVisible();
  expect(window.location.pathname).toBe("/dashboard");
  fireEvent.click(screen.getByRole("link", { name: "Admin dashboard" }));

  expect(
    await screen.findByRole("heading", { name: "Admin console" }),
  ).toBeVisible();
  expect(window.location.pathname).toBe("/admin");
});

it("refreshes the navbar after sign-in and returns to the requested workspace route", async () => {
  const session = jest.spyOn(AuthSessionService.prototype, "getSession");
  jest
    .spyOn(AuthSessionService.prototype, "login")
    .mockImplementation(async () => {
      session.mockResolvedValue(signedIn);
    });
  window.history.replaceState(null, "", "/classes");
  await renderApp();
  fireEvent.click(
    await screen.findByRole("link", { name: "Log in to continue" }),
  );

  fireEvent.change(screen.getByLabelText("Email"), {
    target: { value: "student@example.test" },
  });
  fireEvent.change(screen.getByLabelText("Password"), {
    target: { value: "test-only-password" },
  });
  fireEvent.click(screen.getAllByRole("button", { name: "Sign in" })[1]);

  expect(
    await screen.findByRole("link", { name: "Classes", current: "page" }),
  ).toBeVisible();
  expect(window.location.pathname).toBe("/classes");
  expect(screen.queryByRole("link", { name: "Log in" })).toBeNull();
});
