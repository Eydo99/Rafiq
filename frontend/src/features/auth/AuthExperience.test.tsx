/// <reference types="jest" />
import "@testing-library/jest-dom";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { AppConfigProvider } from "../../controllers/AppConfigContext";
import { AuthSessionService } from "../../services/AuthSessionService";
import { AuthExperience } from "./AuthExperience";

const signedInAccount = {
  userId: "student-id",
  username: "student_1",
  roleCodes: ["STUDENT"],
};

function renderAuth(path: string, signedIn = false) {
  return render(
    <MemoryRouter
      initialEntries={[path]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <AppConfigProvider>
        <AuthExperience
          locale="en"
          account={signedIn ? signedInAccount : null}
          sessionStatus={signedIn ? "signed-in" : "signed-out"}
          onSessionChange={jest.fn()}
        />
      </AppConfigProvider>
    </MemoryRouter>,
  );
}

afterEach(() => jest.restoreAllMocks());

it("shows a generic signup success message after the request succeeds", async () => {
  const signup = jest
    .spyOn(AuthSessionService.prototype, "signup")
    .mockResolvedValue(undefined);
  renderAuth("/signup");

  fireEvent.change(screen.getByLabelText("University email"), {
    target: { value: "person@example.test" },
  });
  fireEvent.change(screen.getByPlaceholderText("youssef_r"), {
    target: { value: "person_1" },
  });
  fireEvent.change(screen.getByLabelText("Password", { selector: "input" }), {
    target: { value: "long-password-value" },
  });
  fireEvent.change(
    screen.getByLabelText("Confirm password", { selector: "input" }),
    {
      target: { value: "long-password-value" },
    },
  );
  fireEvent.click(screen.getAllByRole("button", { name: "Create account" })[1]);

  expect(await screen.findByRole("status")).toHaveTextContent(
    "If this address can be registered, the account is ready to use.",
  );
  expect(signup).toHaveBeenCalledWith(
    "person@example.test",
    "person_1",
    "long-password-value",
  );
});

it("moves a login requiring MFA to the challenge screen", async () => {
  const login = jest
    .spyOn(AuthSessionService.prototype, "login")
    .mockResolvedValue("mfa-required");
  renderAuth("/login");

  fireEvent.change(screen.getByLabelText("Email"), {
    target: { value: "person@example.test" },
  });
  fireEvent.change(screen.getByLabelText("Password", { selector: "input" }), {
    target: { value: "password-value" },
  });
  fireEvent.click(screen.getAllByRole("button", { name: "Sign in" })[1]);

  expect(
    await screen.findByRole("heading", { name: "One quick check." }),
  ).toBeVisible();
  expect(login).toHaveBeenCalledWith("person@example.test", "password-value");
});

it("loads account MFA status and turns off regular-user MFA after proof succeeds", async () => {
  const getStatus = jest
    .spyOn(AuthSessionService.prototype, "getTotpStatus")
    .mockResolvedValue({ enabled: true });
  const disable = jest
    .spyOn(AuthSessionService.prototype, "disableTotp")
    .mockResolvedValue(undefined);
  renderAuth("/account/security", true);

  expect(await screen.findByText("Protected")).toBeVisible();
  fireEvent.click(screen.getByRole("button", { name: "Turn off" }));
  fireEvent.change(
    screen.getByLabelText("Current password", { selector: "input" }),
    {
      target: { value: "password-value" },
    },
  );
  fireEvent.change(screen.getByLabelText("Authenticator code"), {
    target: { value: "123456" },
  });
  fireEvent.click(
    screen.getByRole("button", { name: /Turn off two-step verification/ }),
  );

  await waitFor(() =>
    expect(disable).toHaveBeenCalledWith("password-value", "123456"),
  );
  expect(await screen.findByText("Available")).toBeVisible();
  expect(getStatus).toHaveBeenCalledTimes(1);
});

it("does not offer administrators an option to disable MFA", async () => {
  jest
    .spyOn(AuthSessionService.prototype, "getTotpStatus")
    .mockResolvedValue({ enabled: true });
  render(
    <MemoryRouter
      initialEntries={["/account/security"]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <AppConfigProvider>
        <AuthExperience
          locale="en"
          account={{ ...signedInAccount, roleCodes: ["ADMIN"] }}
          sessionStatus="signed-in"
          onSessionChange={jest.fn()}
        />
      </AppConfigProvider>
    </MemoryRouter>,
  );

  expect(await screen.findByText("Protected")).toBeVisible();
  expect(screen.getByText(/Required for administrators/)).toBeVisible();
  expect(screen.queryByRole("button", { name: "Turn off" })).toBeNull();
});
