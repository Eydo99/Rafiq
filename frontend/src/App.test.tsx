/// <reference types="jest" />
import "@testing-library/jest-dom";
import { fireEvent, render, screen, within } from "@testing-library/react";
import App from "./App";
import { AuthSessionService } from "./services/AuthSessionService";
import { ResourcesApiService } from "./services/ResourcesApiService";

beforeEach(() => {
  window.localStorage.clear();
  jest.spyOn(window, "scrollTo").mockImplementation(() => {});
  jest.spyOn(AuthSessionService.prototype, "getSession").mockResolvedValue({
    userId: "student",
    username: "student",
    roleCodes: ["STUDENT"],
  });
});

afterEach(() => jest.restoreAllMocks());

it("links landing navigation to the Resource workspace and real account paths", async () => {
  window.history.replaceState(null, "", "/");
  render(<App />);
  const navigation = screen.getByRole("navigation", {
    name: "Main navigation",
  });

  expect(
    within(navigation).getByRole("link", { name: "Resources" }),
  ).toHaveAttribute("href", "/resources");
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

it("keeps landing navigation on a resource deep link and points section links home", async () => {
  const load = jest.spyOn(ResourcesApiService.prototype, "getSheetsAndLabs");
  load.mockResolvedValueOnce({ items: [] });
  window.history.replaceState(null, "", "/resources/?tab=sheets");
  render(<App />);
  const navigation = screen.getByRole("navigation", {
    name: "Main navigation",
  });

  expect(
    within(navigation).getByRole("link", { name: "Resources" }),
  ).toHaveAttribute("aria-current", "page");
  expect(
    within(navigation).getByRole("link", { name: "Features" }),
  ).toHaveAttribute("href", "/#features");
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

  fireEvent.click(within(nav).getByRole("link", { name: "Resources" }));
  expect(
    await screen.findByRole("heading", { name: "Due soon" }),
  ).toBeVisible();
  expect(window.location.pathname).toBe("/resources");

  fireEvent.click(screen.getByRole("link", { name: "Saved" }));
  expect(await screen.findByText("No saved resources yet.")).toBeVisible();
  expect(window.location.search).toBe("?tab=saved");

  fireEvent.click(within(nav).getByRole("link", { name: "FAQ" }));
  expect(
    await screen.findByRole("link", { name: "FAQ", current: "location" }),
  ).toBeVisible();
  expect(window.location.hash).toBe("#faq");
  expect(screen.getByRole("navigation", { name: "Main navigation" })).toBe(nav);
});
