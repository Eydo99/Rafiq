/// <reference types="jest" />
import "@testing-library/jest-dom";
import {
  act,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { AppConfigProvider } from "../../controllers/AppConfigContext";
import { AuthSessionService } from "../../services/AuthSessionService";
import type { GoogleSignupDetails } from "../../services/AuthSessionService";
import { ApiNetworkError } from "../../services/HttpClient";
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

beforeEach(() => {
  // Only tests that exercise Google behavior need the discovery request to finish.
  jest
    .spyOn(AuthSessionService.prototype, "getGoogleSignup")
    .mockReturnValue(new Promise(() => {}));
});

afterEach(() => jest.restoreAllMocks());

async function renderWithGoogleResponse(
  path: string,
  details: GoogleSignupDetails,
) {
  let resolveRequest!: (value: GoogleSignupDetails) => void;
  const request = new Promise<GoogleSignupDetails>((resolve) => {
    resolveRequest = resolve;
  });
  jest
    .spyOn(AuthSessionService.prototype, "getGoogleSignup")
    .mockReturnValue(request);
  renderAuth(path);
  await act(async () => {
    resolveRequest(details);
  });
}

function submitSignupForm() {
  fireEvent.change(screen.getByLabelText("University email"), {
    target: { value: "person@gmail.com" },
  });
  fireEvent.change(screen.getByPlaceholderText("youssef_r"), {
    target: { value: "person_1" },
  });
  fireEvent.change(screen.getByLabelText("Password", { selector: "input" }), {
    target: { value: "StrongPass1!" },
  });
  fireEvent.change(
    screen.getByLabelText("Confirm password", { selector: "input" }),
    {
      target: { value: "StrongPass1!" },
    },
  );
  fireEvent.click(screen.getAllByRole("button", { name: "Create account" })[1]);
}

it("updates signup password requirements and strength as the user types", () => {
  renderAuth("/signup");
  const password = screen.getByLabelText("Password", { selector: "input" });

  expect(password).toHaveAccessibleDescription(/8–128 characters required/);
  fireEvent.change(password, { target: { value: "short" } });
  expect(screen.getByText("Weak")).toBeVisible();
  expect(password).toHaveAccessibleDescription(/Lowercase letter met/);
  expect(password).toHaveAccessibleDescription(/Uppercase letter required/);

  fireEvent.change(password, { target: { value: "StrongPass1!" } });
  expect(screen.getByText("Moderate")).toBeVisible();
  expect(password).toHaveAccessibleDescription(/Special character met/);

  fireEvent.change(password, { target: { value: "MountainTrail14!" } });
  expect(screen.getByText("Strong")).toBeVisible();
});

it("keeps signup on verification after a bad code and opens sign-in after a valid code", async () => {
  const signup = jest
    .spyOn(AuthSessionService.prototype, "signup")
    .mockResolvedValue(undefined);
  const verify = jest
    .spyOn(AuthSessionService.prototype, "verifySignupCode")
    .mockRejectedValueOnce(
      new ApiNetworkError("Invalid code", 400, "/signup/verify"),
    )
    .mockResolvedValueOnce(undefined);
  const onSessionChange = jest.fn();
  renderAuth("/signup", false, onSessionChange);

  expect(screen.getByRole("link", { name: "Sign in" })).toHaveClass(
    "rx-switch-link",
  );
  submitSignupForm();

  expect(await screen.findByRole("status")).toHaveTextContent(
    "If this address can be registered, check your inbox for a verification code.",
  );
  expect(signup).toHaveBeenCalledWith(
    "person@gmail.com",
    "person_1",
    "StrongPass1!",
  );
  const code = screen.getByLabelText("Six-digit verification code");
  const verifyButton = screen.getByRole("button", { name: "Verify email" });
  expect(verifyButton).toBeDisabled();

  fireEvent.change(code, { target: { value: "000000" } });
  fireEvent.click(verifyButton);
  expect(await screen.findByRole("alert")).toHaveTextContent(
    "invalid or expired",
  );
  expect(code).toBeVisible();

  fireEvent.paste(code, {
    clipboardData: { getData: () => "012 345" },
  });
  expect(code).toHaveValue("012345");
  fireEvent.click(verifyButton);
  expect(
    await screen.findByLabelText("Email", { selector: "input" }),
  ).toBeVisible();
  expect(verify).toHaveBeenLastCalledWith("person@gmail.com", "012345");
  expect(onSessionChange).not.toHaveBeenCalled();
});

it("enables resend after sixty seconds and restarts the countdown after the request", async () => {
  jest.useFakeTimers();
  try {
    jest
      .spyOn(AuthSessionService.prototype, "signup")
      .mockResolvedValue(undefined);
    const resend = jest
      .spyOn(AuthSessionService.prototype, "resendSignupCode")
      .mockResolvedValue(undefined);
    renderAuth("/signup");

    submitSignupForm();
    const resendButton = await screen.findByRole("button", {
      name: /Resend code/,
    });
    expect(resendButton).toBeDisabled();
    act(() => jest.advanceTimersByTime(59_000));
    expect(resendButton).toBeDisabled();
    act(() => jest.advanceTimersByTime(1000));
    expect(resendButton).toBeEnabled();

    fireEvent.click(resendButton);
    expect(
      await screen.findByText(/If another code can be sent/),
    ).toBeVisible();
    expect(resend).toHaveBeenCalledWith("person@gmail.com");
    expect(resendButton).toBeDisabled();
  } finally {
    jest.useRealTimers();
  }
});

it("prefills Google signup while keeping username and password required", async () => {
  await renderWithGoogleResponse("/signup?google=continue", {
    authorizationUrl: "http://localhost:8080/oauth2/authorization/google",
    email: "student@gmail.com",
  });

  expect(screen.getByLabelText("University email")).toHaveValue(
    "student@gmail.com",
  );
  expect(screen.getByPlaceholderText("youssef_r")).toHaveValue("");
  expect(screen.getByLabelText("Password", { selector: "input" })).toHaveValue(
    "",
  );
  expect(
    screen.getAllByRole("button", { name: "Create account" })[1],
  ).toBeDisabled();
});

it("enables Continue with Google when the backend supplies an authorization URL", async () => {
  await renderWithGoogleResponse("/login", {
    authorizationUrl: "http://localhost:8080/oauth2/authorization/google",
    email: null,
  });

  expect(
    screen.getByRole("button", { name: /Continue with Google/ }),
  ).toBeEnabled();
});

it("allows ordinary signup when the Google signup claim has expired", async () => {
  const signup = jest
    .spyOn(AuthSessionService.prototype, "signup")
    .mockResolvedValue(undefined);
  await renderWithGoogleResponse("/signup?google=continue", {
    authorizationUrl: null,
    email: null,
  });

  expect(await screen.findByRole("alert")).toHaveTextContent(
    "Google signup has expired",
  );
  expect(screen.getByLabelText("University email")).toBeEnabled();
  expect(screen.getByLabelText("University email")).toHaveValue("");

  submitSignupForm();

  expect(
    await screen.findByRole("heading", { name: "Verify your email" }),
  ).toBeVisible();
  expect(signup).toHaveBeenCalledWith(
    "person@gmail.com",
    "person_1",
    "StrongPass1!",
  );
});

it("requires explicit confirmation to link Google after local sign-in", async () => {
  const link = jest
    .spyOn(AuthSessionService.prototype, "linkGoogleAccount")
    .mockResolvedValue(undefined);
  renderAuth("/login?google=confirm-link", true);

  expect(link).not.toHaveBeenCalled();
  fireEvent.click(screen.getByRole("button", { name: "Link Google account" }));

  await waitFor(() => expect(link).toHaveBeenCalledTimes(1));
});

it("starts Google-backed admin enrollment without a password field", async () => {
  const start = jest
    .spyOn(AuthSessionService.prototype, "startGoogleRequiredMfaEnrollment")
    .mockResolvedValue({
      provisioningUri: "otpauth://totp/Rafiq?secret=ADMIN_SETUP_SECRET",
      expirationTime: new Date(Date.now() + 60_000).toISOString(),
    });
  renderAuth("/login/mfa/enrollment?google=continue");

  expect(
    screen.queryByLabelText("Confirm your password", { selector: "input" }),
  ).toBeNull();
  fireEvent.click(screen.getByRole("button", { name: /Continue to setup/ }));
  expect(
    await screen.findByRole("heading", { name: "Add your authenticator." }),
  ).toBeVisible();
  expect(start).toHaveBeenCalledTimes(1);
});

it("keeps the password visibility toggle inside the password field", () => {
  renderAuth("/login");
  const password = screen.getByLabelText("Password", { selector: "input" });
  const showPassword = screen.getByRole("button", { name: "Show password" });

  expect(password).toHaveAttribute("type", "password");
  fireEvent.click(showPassword);
  expect(password).toHaveAttribute("type", "text");
  expect(screen.getByRole("button", { name: "Hide password" })).toHaveAttribute(
    "aria-pressed",
    "true",
  );
  fireEvent.click(screen.getByRole("button", { name: "Hide password" }));
  expect(password).toHaveAttribute("type", "password");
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
      expirationTime: new Date(Date.now() + 60_000).toISOString(),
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
  expect(
    screen.getByRole("img", { name: "Authenticator setup QR code" }),
  ).toBeVisible();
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

it("shows local QR setup and lets a regular user restart an expired enrollment", async () => {
  jest
    .spyOn(AuthSessionService.prototype, "getTotpStatus")
    .mockResolvedValue({ enabled: false });
  const startEnrollment = jest
    .spyOn(AuthSessionService.prototype, "startTotpEnrollment")
    .mockResolvedValue({
      provisioningUri:
        "otpauth://totp/Rafiq:student?secret=USER_SETUP_SECRET&issuer=Rafiq",
      expirationTime: "2000-01-01T00:00:00Z",
    });
  renderAuth("/account/security", true);

  expect(await screen.findByText("Available")).toBeVisible();
  fireEvent.click(screen.getByRole("button", { name: /Set up now/ }));
  fireEvent.change(
    screen.getByLabelText("Current password", { selector: "input" }),
    { target: { value: "password-value" } },
  );
  fireEvent.click(screen.getByRole("button", { name: "Continue →" }));

  expect(await screen.findByRole("alert")).toHaveTextContent(
    "This authenticator setup expired.",
  );
  expect(startEnrollment).toHaveBeenCalledWith("password-value");
  fireEvent.click(screen.getByRole("button", { name: "Restart setup" }));
  expect(
    await screen.findByRole("heading", { name: "Start with your password." }),
  ).toBeVisible();
  expect(
    screen.queryByRole("img", { name: "Authenticator setup QR code" }),
  ).toBeNull();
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
