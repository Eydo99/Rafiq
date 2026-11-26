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

function renderAuth(
  path: string,
  signedIn = false,
  onSessionChange = jest.fn(),
) {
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
          onSessionChange={onSessionChange}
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

it("guides an admin through required MFA enrollment before refreshing the session", async () => {
  const login = jest
    .spyOn(AuthSessionService.prototype, "login")
    .mockResolvedValue("mfa-enrollment-required");
  const startEnrollment = jest
    .spyOn(AuthSessionService.prototype, "startRequiredMfaEnrollment")
    .mockResolvedValue({
      provisioningUri: "otpauth://totp/Rafiq?secret=ADMIN_SETUP_SECRET",
      expirationTime: "2026-11-27T12:10:00Z",
    });
  const confirmEnrollment = jest
    .spyOn(AuthSessionService.prototype, "confirmRequiredMfaEnrollment")
    .mockResolvedValue({
      recoveryCodes: ["recovery-code-01", "recovery-code-02"],
    });
  const onSessionChange = jest.fn();
  renderAuth("/login", false, onSessionChange);

  fireEvent.change(screen.getByLabelText("Email"), {
    target: { value: "admin@example.test" },
  });
  fireEvent.change(screen.getByLabelText("Password", { selector: "input" }), {
    target: { value: "password-value" },
  });
  fireEvent.click(screen.getAllByRole("button", { name: "Sign in" })[1]);

  expect(
    await screen.findByRole("heading", { name: "Set up your authenticator." }),
  ).toBeVisible();
  expect(login).toHaveBeenCalledWith("admin@example.test", "password-value");

  fireEvent.change(
    screen.getByLabelText("Confirm your password", { selector: "input" }),
    { target: { value: "password-value" } },
  );
  fireEvent.click(screen.getByRole("button", { name: /Continue to setup/ }));

  expect(await screen.findByText("ADMIN_SETUP_SECRET")).toBeVisible();
  expect(startEnrollment).toHaveBeenCalledWith("password-value");
  fireEvent.change(screen.getByLabelText("Six-digit authenticator code"), {
    target: { value: "123456" },
  });
  fireEvent.click(
    screen.getByRole("button", { name: /Verify and protect account/ }),
  );

  expect(await screen.findByText("recovery-code-01")).toBeVisible();
  expect(confirmEnrollment).toHaveBeenCalledWith("123456");
  const continueButton = screen.getByRole("button", {
    name: /Continue to Rafiq/,
  });
  expect(continueButton).toBeDisabled();
  fireEvent.click(
    screen.getByRole("checkbox", { name: /I have saved these recovery codes/ }),
  );
  fireEvent.click(continueButton);
  expect(onSessionChange).toHaveBeenCalledTimes(1);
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
