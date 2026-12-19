/// <reference types="jest" />
import "@testing-library/jest-dom";
import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { CharacterStage } from "./CharacterStage";
import { WorkspaceCompanion } from "./WorkspaceCompanion";

beforeEach(() => {
  window.localStorage.clear();
});

it("transitions seamlessly from intro clip to continuous loop clip and switches on password focus override", () => {
  const { rerender } = render(
    <CharacterStage
      introSrc="/characters/rafiq-intro.webm"
      loopSrc="/characters/rafiq-loop.webm"
      overrideLoopSrc="/characters/rafiq-password.webm"
      overrideActive={false}
      posterSrc="/characters/rafiq-loop.webp"
      overridePosterSrc="/characters/rafiq-password.webp"
      alt="Rafiq companion"
    />,
  );

  const introVideo = screen.getByTestId("character-video-intro");
  const loopVideo = screen.getByTestId("character-video-loop");
  const overrideVideo = screen.getByTestId("character-video-override");

  expect(introVideo).toHaveAttribute("data-visible", "true");
  expect(loopVideo).toHaveAttribute("data-visible", "false");
  expect(overrideVideo).toHaveAttribute("data-visible", "false");

  // Intro ends -> seamlessly activates the continuous loop video
  fireEvent.ended(introVideo);
  expect(introVideo).toHaveAttribute("data-visible", "false");
  expect(loopVideo).toHaveAttribute("data-visible", "true");

  // Focusing password input switches to Rafiq closing his eyes
  rerender(
    <CharacterStage
      introSrc="/characters/rafiq-intro.webm"
      loopSrc="/characters/rafiq-loop.webm"
      overrideLoopSrc="/characters/rafiq-password.webm"
      overrideActive={true}
      posterSrc="/characters/rafiq-loop.webp"
      overridePosterSrc="/characters/rafiq-password.webp"
      alt="Rafiq covering his eyes"
    />,
  );
  expect(overrideVideo).toHaveAttribute("data-visible", "true");
});

it("shows Fajr across /dashboard and /planner, and Malik on /projects with first-time welcome", () => {
  const { unmount } = render(
    <MemoryRouter
      initialEntries={["/projects"]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <WorkspaceCompanion
        locale="en"
        username="Hany"
        userId="u-1"
        signedIn={true}
      />
    </MemoryRouter>,
  );

  expect(screen.getByRole("dialog", { name: "Malik" })).toBeVisible();
  expect(
    screen.getByText(/Welcome Hany! Happy to see you in Project Management/),
  ).toBeVisible();

  fireEvent.click(screen.getByRole("button", { name: "Next →" }));
  expect(
    screen.getByText(/Break big deliverables into clear steps/),
  ).toBeVisible();

  fireEvent.click(screen.getByRole("button", { name: /Let's go!/ }));
  expect(
    screen.queryByRole("dialog", { name: "Malik" }),
  ).not.toBeInTheDocument();

  // Re-opening /projects later keeps Malik's loop docked without popping the welcome dialog again
  unmount();
  const { unmount: unmountSecond } = render(
    <MemoryRouter
      initialEntries={["/projects/proj-1"]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <WorkspaceCompanion
        locale="en"
        username="Hany"
        userId="u-1"
        signedIn={true}
      />
    </MemoryRouter>,
  );

  expect(
    screen.queryByRole("dialog", { name: "Malik" }),
  ).not.toBeInTheDocument();
  expect(screen.getByText(/Malik/)).toBeVisible();

  // Opening /planner shows Fajr (shared across /dashboard and /planner)
  unmountSecond();
  const { unmount: unmountThird } = render(
    <MemoryRouter
      initialEntries={["/planner"]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <WorkspaceCompanion
        locale="en"
        username="Hany"
        userId="u-1"
        signedIn={true}
      />
    </MemoryRouter>,
  );
  expect(screen.getByRole("dialog", { name: "Fajr" })).toBeVisible();

  // Opening /resources (Sheets, Labs & Study Room) shows Rawi
  unmountThird();
  render(
    <MemoryRouter
      initialEntries={["/resources?tab=sheets"]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <WorkspaceCompanion
        locale="en"
        username="Hany"
        userId="u-1"
        signedIn={true}
      />
    </MemoryRouter>,
  );
  expect(screen.getByRole("dialog", { name: "Rawi" })).toBeVisible();
  expect(
    screen.getByText(/every lecture, sheet, and lab from your classes/),
  ).toBeVisible();
});
