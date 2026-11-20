/// <reference types="jest" />
import "@testing-library/jest-dom";
import { fireEvent, render, screen, within } from "@testing-library/react";
import App from "./App";
import { AuthSessionService } from "./services/AuthSessionService";
import { ApiNetworkError } from "./services/HttpClient";
import { ResourcesApiService } from "./services/ResourcesApiService";

beforeEach(() => {
  window.localStorage.clear();
  jest.spyOn(window, "scrollTo").mockImplementation(() => { });
  jest
    .spyOn(AuthSessionService.prototype, "getSession")
    .mockRejectedValue(
      new ApiNetworkError("Sign-in required", 401, "/session"),
    );
});

afterEach(() => jest.restoreAllMocks());

it("hides workspace links before sign-in and keeps account paths", async () => {
  window.history.replaceState(null, "", "/");
  render(<App />);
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
  render(<App />);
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
  ).toEqual(["Home", "Dashboard", "Study", "Chat", "Classes", "Communities"]);
  expect(within(navigation).queryByRole("link", { name: "Log in" })).toBeNull();
  expect(
    await screen.findByRole("heading", { name: "Sheets & Labs" }),
  ).toBeVisible();
  expect(await screen.findByText("You’re all caught up.")).toBeVisible();
  load.mockRestore();
});

it.each([
  ["/login", "Log in"],
  ["/signup", "Sign up"],
  ["/resources-old", "Page not found"],
])(
  "routes %s to its own screen inside the shared layout",
  async (path, title) => {
    window.history.replaceState(null, "", path);
    render(<App />);

    expect(
      screen.getByRole("navigation", { name: "Main navigation" }),
    ).toBeVisible();
    expect(await screen.findByRole("heading", { name: title })).toBeVisible();
  },
);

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
  render(<App />);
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

it("refreshes the navbar after sign-in and returns to the requested workspace route", async () => {
  const session = jest.spyOn(AuthSessionService.prototype, "getSession");
  jest
    .spyOn(AuthSessionService.prototype, "login")
    .mockImplementation(async () => {
      session.mockResolvedValue(signedIn);
    });
  window.history.replaceState(null, "", "/classes");
  render(<App />);
  fireEvent.click(
    await screen.findByRole("link", { name: "Log in to continue" }),
  );

  fireEvent.change(screen.getByLabelText("Email"), {
    target: { value: "student@example.test" },
  });
  fireEvent.change(screen.getByLabelText("Password"), {
    target: { value: "test-only-password" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Log in" }));

  expect(
    await screen.findByRole("link", { name: "Classes", current: "page" }),
  ).toBeVisible();
  expect(window.location.pathname).toBe("/classes");
  expect(screen.queryByRole("link", { name: "Log in" })).toBeNull();
});
