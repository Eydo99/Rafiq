import { createHmac } from "node:crypto";
import { expect, test } from "@playwright/test";
import type { Page } from "@playwright/test";
import { Pool } from "pg";

const randomSuffix = () =>
  `${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;

const oidcEnabled = process.env.E2E_OIDC === "1";

async function startGoogle(page: Page): Promise<void> {
  await page.goto("/login");
  await page.getByRole("button", { name: "Continue with Google" }).click();
  await expect(page).toHaveURL(/^http:\/\/127\.0\.0\.1:8091\/authorize\?/);
}

async function authorizeGoogle(page: Page, email: string): Promise<string> {
  await startGoogle(page);
  await page.getByLabel("Test identity email").fill(email);
  const callback = page.waitForRequest(
    (request) =>
      new URL(request.url()).pathname === "/login/oauth2/code/google",
  );
  await page.getByRole("button", { name: "Authorize" }).click();
  return (await callback).url();
}

async function expectSignedOut(page: Page): Promise<void> {
  expect((await page.request.get("/api/auth/session")).status()).toBe(401);
}

const mailpitUrl = process.env.E2E_MAILPIT_URL ?? "http://127.0.0.1:8025";

async function signupCodeFromMailpit(
  page: Page,
  email: string,
): Promise<string> {
  let messageId: string | undefined;
  await expect
    .poll(
      async () => {
        const response = await page.request.get(
          `${mailpitUrl}/api/v1/messages`,
        );
        if (!response.ok()) return false;
        const inbox = (await response.json()) as {
          messages:
            { ID: string; Subject: string; To: { Address: string }[] }[] | null;
        };
        messageId = inbox.messages?.find(
          (message) =>
            message.Subject === "Your Rafiq verification code" &&
            message.To.some((recipient) => recipient.Address === email),
        )?.ID;
        return Boolean(messageId);
      },
      {
        message: "Wait for the signup verification email in Mailpit",
        timeout: 10_000,
      },
    )
    .toBe(true);

  const message = await page.request.get(
    `${mailpitUrl}/api/v1/message/${messageId}`,
  );
  expect(message.ok()).toBeTruthy();
  const { Text } = (await message.json()) as { Text: string };
  const code = Text.match(/verification code is ([0-9]{6})/)?.[1];
  if (!code) throw new Error("Signup email did not contain a six-digit code");
  return code;
}

async function completeSignup(
  page: Page,
  email: string,
  username: string,
  password: string,
  checkInvalidCode = false,
): Promise<void> {
  await page.goto("/signup");
  await page.getByLabel("University email").fill(email);
  await submitSignup(page, email, username, password, checkInvalidCode);
}

async function submitSignup(
  page: Page,
  email: string,
  username: string,
  password: string,
  checkInvalidCode = false,
): Promise<void> {
  await page.getByLabel("Username").fill(username);
  const passwords = page.locator('form.rx-form input[type="password"]');
  await passwords.nth(0).fill(password);
  await passwords.nth(1).fill(password);
  await page.locator('form.rx-form button[type="submit"]').click();

  await expect(
    page.getByRole("heading", { name: "Verify your email" }),
  ).toBeVisible();
  await expect(page.getByRole("status")).toContainText("check your inbox");
  await expect(
    page.getByRole("button", { name: /Resend code/ }),
  ).toBeDisabled();
  const code = await signupCodeFromMailpit(page, email);
  const codeInput = page.getByLabel("Six-digit verification code");

  if (checkInvalidCode) {
    await codeInput.fill(code === "000000" ? "000001" : "000000");
    await page.getByRole("button", { name: "Verify email" }).click();
    await expect(page.getByRole("alert")).toContainText("invalid or expired");
  }

  await codeInput.fill(code);
  await page.getByRole("button", { name: "Verify email" }).click();
  await expect(page).toHaveURL(/\/login$/);
}

function currentTotp(secret: string, stepOffset = 0): string {
  const alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  let bits = "";
  for (const char of secret.replace(/=+$/, "")) {
    const value = alphabet.indexOf(char.toUpperCase());
    if (value < 0) throw new Error("Invalid Base32 TOTP secret");
    bits += value.toString(2).padStart(5, "0");
  }
  const bytes: number[] = [];
  for (let i = 0; i + 8 <= bits.length; i += 8) {
    bytes.push(Number.parseInt(bits.slice(i, i + 8), 2));
  }
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(
    BigInt(Math.floor(Date.now() / 30_000) + stepOffset),
  );
  const digest = createHmac("sha1", Buffer.from(bytes))
    .update(counter)
    .digest();
  const offset = digest[digest.length - 1] & 15;
  return String(
    (digest.readUInt32BE(offset) & 0x7fffffff) % 1_000_000,
  ).padStart(6, "0");
}

async function promoteSignupToAdmin(email: string): Promise<void> {
  const pool = new Pool({
    connectionString:
      process.env.E2E_DATABASE_URL ??
      "postgres://app:app@localhost:5433/rafiq_e2e",
  });
  try {
    const client = await pool.connect();
    try {
      await client.query("BEGIN");
      const user = await client.query<{ id: string }>(
        "SELECT id FROM app_user WHERE canonical_email = lower($1)",
        [email],
      );
      expect(user.rowCount).toBe(1);
      await client.query(
        "DELETE FROM app_user_role WHERE user_id = $1 AND role_code = 'STUDENT'",
        [user.rows[0].id],
      );
      await client.query(
        "INSERT INTO app_user_role (user_id, role_code) VALUES ($1, 'ADMIN')",
        [user.rows[0].id],
      );
      await client.query("COMMIT");
    } catch (error) {
      await client.query("ROLLBACK");
      throw error;
    } finally {
      client.release();
    }
  } finally {
    await pool.end();
  }
}

async function enrollMfa(page: Page, password: string) {
  await page.goto("/account/security");
  await expect(page.getByRole("heading", { name: "Security" })).toBeVisible();
  await page.getByRole("button", { name: /Set up now/ }).click();
  await page
    .getByLabel("Current password", { selector: "input" })
    .fill(password);

  const setupPromise = page.waitForResponse((response) =>
    response.url().includes("/api/auth/totp/enrollment/start"),
  );
  await page.getByRole("button", { name: /Continue/ }).click();
  const setupResponse = await setupPromise;
  expect(setupResponse.ok()).toBeTruthy();
  const body = (await setupResponse.json()) as { provisioningUri: string };
  const secret = new URL(body.provisioningUri).searchParams.get("secret");
  expect(secret).toBeTruthy();

  await page.getByLabel("Six-digit code").fill(currentTotp(secret!));
  await page
    .getByRole("button", { name: /Enable two-step verification/ })
    .click();
  await expect(
    page.getByRole("heading", { name: "Save these now." }),
  ).toBeVisible();
  const recoveryCodes = await page.locator(".rx-codes code").allTextContents();
  expect(recoveryCodes.length).toBeGreaterThan(0);
  await page.getByLabel("I saved these codes somewhere safe.").check();
  await page.getByRole("button", { name: "Finish →" }).click();
  return { secret, recoveryCodes };
}

test.describe("Google OIDC browser journeys", () => {
  // eslint-disable-next-line jest/valid-title -- Playwright supports a suite-wide skip condition.
  test.skip(!oidcEnabled, "Requires the loopback OIDC provider");

  test("provider denial and replayed callback leave the browser signed out", async ({
    page,
  }) => {
    await startGoogle(page);
    await page.getByRole("button", { name: "Deny" }).click();
    await expect(page).toHaveURL(/\/login\?google=unavailable$/);
    await expectSignedOut(page);

    const email = `replay_${randomSuffix()}@gmail.com`;
    const callback = await authorizeGoogle(page, email);
    await expect(page).toHaveURL(/\/signup\?google=continue$/);
    await expect(page.getByLabel("University email")).toHaveValue(email);
    await expectSignedOut(page);
    await page.goto(callback);
    await expect(page).toHaveURL(/\/login\?google=unavailable$/);
    await expectSignedOut(page);
    const details = await page.request.get("/api/auth/signup/google");
    expect(details.ok()).toBeTruthy();
    expect((await details.json()).email).toBeNull();
  });

  test("an email match requires password sign-in and explicit linking", async ({
    page,
  }) => {
    const username = `link_${randomSuffix()}`;
    const email = `${username}@gmail.com`;
    const password = "E2E-only-Strong-Password-2026!";
    await completeSignup(page, email, username, password);

    for (const link of [false, true]) {
      await authorizeGoogle(page, email);
      await expect(page).toHaveURL(/\/login\?google=existing$/);
      await expectSignedOut(page);
      await page.getByLabel("Email").fill(email);
      await page.locator('form.rx-form input[type="password"]').fill(password);
      await page.locator('form.rx-form button[type="submit"]').click();
      if (link) {
        await page.getByRole("button", { name: "Link Google account" }).click();
      } else {
        await page.getByRole("link", { name: "Skip for now" }).click();
      }
      await expect(page).toHaveURL(/\/resources(?:\/|$)/);
      await page.goto("/account/security");
      await page.getByRole("button", { name: "Sign out" }).click();
      await expect(page).toHaveURL(/\/login$/);
      await expectSignedOut(page);
    }

    await authorizeGoogle(page, email);
    await expect(page).toHaveURL(/\/resources(?:\/|$)/);
    const session = await page.request.get("/api/auth/session");
    expect(session.ok()).toBeTruthy();
    expect((await session.json()).username).toBe(username);
  });

  test("verified Google signup and password sign-in share the MFA gate", async ({
    page,
  }) => {
    const username = `g_mfa_${randomSuffix()}`;
    const email = `${username}@gmail.com`;
    const password = "E2E-only-Strong-Password-2026!";

    await authorizeGoogle(page, email);
    await expect(page).toHaveURL(/\/signup\?google=continue$/);
    await expect(page.getByLabel("University email")).toHaveValue(email);
    await expectSignedOut(page);
    await submitSignup(page, email, username, password);

    await authorizeGoogle(page, email);
    await expect(page).toHaveURL(/\/resources(?:\/|$)/);
    const initialSession = await page.request.get("/api/auth/session");
    expect(initialSession.ok()).toBeTruthy();
    const { userId } = await initialSession.json();
    expect(userId).toBeTruthy();
    const { recoveryCodes } = await enrollMfa(page, password);

    await page.goto("/account/security");
    await page.getByRole("button", { name: "Sign out" }).click();
    await expect(page).toHaveURL(/\/login$/);
    await page.getByLabel("Email").fill(email);
    await page.locator('form.rx-form input[type="password"]').fill(password);
    await page.locator('form.rx-form button[type="submit"]').click();
    await expect(page).toHaveURL(/\/login\/mfa$/);
    await expectSignedOut(page);
    await page
      .getByLabel("Authenticator or recovery code")
      .fill(recoveryCodes[0]);
    await page.getByRole("button", { name: /Verify and continue/ }).click();
    await expect(page).toHaveURL(/\/resources(?:\/|$)/);
    const passwordSession = await page.request.get("/api/auth/session");
    expect(passwordSession.ok()).toBeTruthy();
    expect((await passwordSession.json()).userId).toBe(userId);

    await page.goto("/account/security");
    await page.getByRole("button", { name: "Sign out" }).click();
    await expect(page).toHaveURL(/\/login$/);
    await authorizeGoogle(page, email);
    await expect(page).toHaveURL(/\/login\/mfa$/);
    await expectSignedOut(page);
    await page
      .getByLabel("Authenticator or recovery code")
      .fill(recoveryCodes[1]);
    await page.getByRole("button", { name: /Verify and continue/ }).click();
    await expect(page).toHaveURL(/\/resources(?:\/|$)/);
    const googleSession = await page.request.get("/api/auth/session");
    expect(googleSession.ok()).toBeTruthy();
    expect((await googleSession.json()).userId).toBe(userId);
  });
});

test.describe("authentication browser journeys", () => {
  test("signup then sign in creates a server session and logout clears it", async ({
    page,
  }) => {
    const suffix = randomSuffix();
    const email = `e2e_${suffix}@gmail.com`;
    const username = `e2e_${suffix}`;
    const password = "E2E-only-Strong-Password-2026!";

    await completeSignup(page, email, username, password, true);

    await page.getByLabel("Email").fill(email);
    await page.locator('form.rx-form input[type="password"]').fill(password);
    await page.locator('form.rx-form button[type="submit"]').click();

    await expect(page).toHaveURL(/\/resources(?:\/|$)/);
    const session = await page.request.get("/api/auth/session");
    expect(session.status()).toBe(200);

    const logoutToken = await page.request.get("/api/auth/csrf");
    expect(logoutToken.ok()).toBeTruthy();
    const csrf = (await logoutToken.json()) as {
      headerName: string;
      token: string;
    };
    const logout = await page.request.post("/api/auth/logout", {
      headers: { [csrf.headerName]: csrf.token },
      data: {},
    });
    expect(logout.status()).toBe(204);
    await page.goto("/login");

    const sessionAfterLogout = await page.request.get("/api/auth/session");
    expect(sessionAfterLogout.status()).toBe(401);
  });

  test("unknown email and incorrect password show the same public error", async ({
    page,
  }) => {
    const password = "E2E-only-Strong-Password-2026!";
    const suffix = randomSuffix();
    const email = `known_${suffix}@gmail.com`;
    await completeSignup(page, email, `known_${suffix}`, password);

    const errors: string[] = [];
    for (const candidateEmail of [email, `missing_${suffix}@gmail.com`]) {
      await page.goto("/login");
      await page.getByLabel("Email").fill(candidateEmail);
      await page
        .locator('form.rx-form input[type="password"]')
        .fill("wrong-password");
      await page.locator('form.rx-form button[type="submit"]').click();
      const error = page.getByRole("alert");
      await expect(error).toBeVisible();
      errors.push((await error.innerText()).trim());
    }
    expect(errors[0]).toBe(errors[1]);
  });

  test("CSRF-protected signup rejects a write without a token", async ({
    request,
  }) => {
    const response = await request.post("/api/auth/signup", {
      data: {
        email: `csrf_${randomSuffix()}@gmail.com`,
        username: `csrf_${randomSuffix()}`,
        password: "E2E-only-Strong-Password-2026!",
      },
    });
    expect(response.status()).toBe(403);
  });

  test("private session endpoint refuses an unauthenticated browser", async ({
    request,
  }) => {
    const response = await request.get("/api/auth/session");
    expect(response.status()).toBe(401);
  });

  test("regular user enrolls in MFA and signs in with a one-time recovery code", async ({
    page,
  }) => {
    const suffix = randomSuffix();
    const email = `mfa_${suffix}@gmail.com`;
    const username = `mfa_${suffix}`;
    const password = "E2E-only-Strong-Password-2026!";

    await completeSignup(page, email, username, password);

    await page.getByLabel("Email").fill(email);
    await page.locator('form.rx-form input[type="password"]').fill(password);
    await page.locator('form.rx-form button[type="submit"]').click();
    await expect(page).toHaveURL(/\/resources(?:\/|$)/);
    const { secret, recoveryCodes } = await enrollMfa(page, password);

    await page.goto("/account/security");
    await page.getByRole("button", { name: "Sign out" }).click();
    await page.getByLabel("Email").fill(email);
    await page.locator('form.rx-form input[type="password"]').fill(password);
    await page.locator('form.rx-form button[type="submit"]').click();
    await expect(page).toHaveURL(/\/login\/mfa$/);
    await page
      .getByLabel("Authenticator or recovery code")
      .fill(recoveryCodes[0]);
    await page.getByRole("button", { name: /Verify and continue/ }).click();
    await expect(page).toHaveURL(/\/resources(?:\/|$)/);

    await page.goto("/account/security");
    await page.getByRole("button", { name: "Sign out" }).click();
    await page.getByLabel("Email").fill(email);
    await page.locator('form.rx-form input[type="password"]').fill(password);
    await page.locator('form.rx-form button[type="submit"]').click();
    await expect(page).toHaveURL(/\/login\/mfa$/);
    await page
      .getByLabel("Authenticator or recovery code")
      .fill(recoveryCodes[0]);
    await page.getByRole("button", { name: /Verify and continue/ }).click();
    await expect(page.getByRole("alert")).toContainText(
      "information needs correction",
    );
    await page
      .getByLabel("Authenticator or recovery code")
      .fill(currentTotp(secret!, 1));
    await page.getByRole("button", { name: /Verify and continue/ }).click();
    await expect(page).toHaveURL(/\/resources(?:\/|$)/);

    await page.goto("/account/security");
    await page.getByRole("button", { name: "Generate new codes" }).click();
    await page
      .getByLabel("Current password", { selector: "input" })
      .fill(password);
    await page.getByRole("button", { name: "Use a recovery code" }).click();
    await page.getByLabel("Unused recovery code").fill(recoveryCodes[1]);
    await page
      .getByLabel("I understand the current recovery codes will stop working.")
      .check();
    await page
      .getByRole("button", { name: /Generate new codes/ })
      .last()
      .click();
    await expect(
      page.getByRole("heading", { name: "Save these now." }),
    ).toBeVisible();
    const replacementCodes = await page
      .locator(".rx-codes code")
      .allTextContents();
    expect(replacementCodes).toHaveLength(10);
    expect(replacementCodes).not.toContain(recoveryCodes[0]);

    await page.getByLabel("I saved these codes somewhere safe.").check();
    await page.getByRole("button", { name: "Finish →" }).click();
    await page.getByRole("button", { name: "Turn off" }).click();
    await page
      .getByLabel("Current password", { selector: "input" })
      .fill(password);
    await page.getByLabel("Unused recovery code").fill(replacementCodes[0]);
    await page
      .getByRole("button", { name: /Turn off two-step verification/ })
      .click();
    await expect(page.getByText("Available", { exact: true })).toBeVisible();
    const totpStatus = await page.request.get("/api/auth/totp/status");
    expect(totpStatus.ok()).toBeTruthy();
    await expect(totpStatus.json()).resolves.toEqual({ enabled: false });
  });

  test("admin must enroll in MFA before receiving a full session", async ({
    page,
  }) => {
    const suffix = randomSuffix();
    const email = `admin_${suffix}@gmail.com`;
    const username = `admin_${suffix}`;
    const password = "E2E-only-Strong-Password-2026!";

    await completeSignup(page, email, username, password);
    await promoteSignupToAdmin(email);

    await page.getByLabel("Email").fill(email);
    await page.locator('form.rx-form input[type="password"]').fill(password);
    await page.locator('form.rx-form button[type="submit"]').click();
    await expect(page).toHaveURL(/\/login\/mfa\/enrollment$/);
    const sessionBeforeEnrollment = await page.request.get("/api/auth/session");
    expect(sessionBeforeEnrollment.status()).toBe(401);

    await page
      .getByLabel("Confirm your password", { selector: "input" })
      .fill(password);
    const startPromise = page.waitForResponse((response) =>
      response.url().includes("/api/auth/login/mfa/enrollment/start"),
    );
    await page.getByRole("button", { name: /Continue to setup/ }).click();
    const startResponse = await startPromise;
    expect(startResponse.ok()).toBeTruthy();
    const setup = (await startResponse.json()) as { provisioningUri: string };
    const secret = new URL(setup.provisioningUri).searchParams.get("secret");
    expect(secret).toBeTruthy();

    await page
      .getByLabel("Six-digit authenticator code")
      .fill(currentTotp(secret!));
    await page
      .getByRole("button", { name: /Verify and protect account/ })
      .click();
    await expect(
      page.getByRole("heading", { name: "Save these before continuing." }),
    ).toBeVisible();
    await expect(page.locator(".rx-codes code")).toHaveCount(10);
    await page
      .getByLabel("I have saved these recovery codes somewhere safe.")
      .check();
    await page.getByRole("button", { name: /Continue to Rafiq/ }).click();

    await expect(page).toHaveURL(/\/resources(?:\/|$)/);
    const authenticatedSession = await page.request.get("/api/auth/session");
    expect(authenticatedSession.status()).toBe(200);
    await expect(authenticatedSession.json()).resolves.toMatchObject({
      roleCodes: ["ADMIN"],
    });

    await page.goto("/account/security");
    await expect(
      page.getByText("Required for administrators", { exact: false }),
    ).toBeVisible();
    await expect(page.getByRole("button", { name: "Turn off" })).toHaveCount(0);
    const csrfResponse = await page.request.get("/api/auth/csrf");
    const csrf = (await csrfResponse.json()) as {
      headerName: string;
      token: string;
    };
    const disableResponse = await page.request.post("/api/auth/totp/disable", {
      headers: { [csrf.headerName]: csrf.token },
      data: { currentPassword: password, code: currentTotp(secret!, 1) },
    });
    expect(disableResponse.status()).toBe(403);
  });

  test("regular user replaces an authenticator and signs in with the new factor", async ({
    page,
  }) => {
    const suffix = randomSuffix();
    const email = `replace_${suffix}@gmail.com`;
    const username = `replace_${suffix}`;
    const password = "E2E-only-Strong-Password-2026!";

    await completeSignup(page, email, username, password);

    await page.getByLabel("Email").fill(email);
    await page.locator('form.rx-form input[type="password"]').fill(password);
    await page.locator('form.rx-form button[type="submit"]').click();
    await expect(page).toHaveURL(/\/resources(?:\/|$)/);
    await page.goto("/account/security");
    await page.getByRole("button", { name: /Set up now/ }).click();
    await page
      .getByLabel("Current password", { selector: "input" })
      .fill(password);
    const initialSetupPromise = page.waitForResponse((response) =>
      response.url().includes("/api/auth/totp/enrollment/start"),
    );
    await page.getByRole("button", { name: /Continue/ }).click();
    const initialSetup = await initialSetupPromise;
    const initialBody = (await initialSetup.json()) as {
      provisioningUri: string;
    };
    const initialSecret = new URL(initialBody.provisioningUri).searchParams.get(
      "secret",
    );
    expect(initialSecret).toBeTruthy();
    await page.getByLabel("Six-digit code").fill(currentTotp(initialSecret!));
    await page
      .getByRole("button", { name: /Enable two-step verification/ })
      .click();
    await expect(
      page.getByRole("heading", { name: "Save these now." }),
    ).toBeVisible();
    const initialRecoveryCodes = await page
      .locator(".rx-codes code")
      .allTextContents();
    await page.getByLabel("I saved these codes somewhere safe.").check();
    await page.getByRole("button", { name: "Finish →" }).click();

    await page.goto("/account/security");
    await page
      .getByRole("button", { name: "Replace authenticator" })
      .last()
      .click();
    await page
      .getByLabel("Current password", { selector: "input" })
      .fill(password);
    await page.getByRole("button", { name: "Use a recovery code" }).click();
    await page.getByLabel("Unused recovery code").fill(initialRecoveryCodes[0]);
    const replacementStartPromise = page.waitForResponse((response) =>
      response.url().includes("/api/auth/totp/enrollment/replacement/start"),
    );
    await page
      .getByRole("button", { name: /Continue to new authenticator/ })
      .click();
    const replacementStart = await replacementStartPromise;
    expect(replacementStart.ok()).toBeTruthy();
    const replacementBody = (await replacementStart.json()) as {
      provisioningUri: string;
    };
    const replacementSecret = new URL(
      replacementBody.provisioningUri,
    ).searchParams.get("secret");
    expect(replacementSecret).toBeTruthy();
    await page
      .getByLabel("Six-digit code")
      .fill(currentTotp(replacementSecret!));
    await page.getByRole("button", { name: /Confirm replacement/ }).click();
    await expect(
      page.getByRole("heading", { name: "Save these now." }),
    ).toBeVisible();
    const newRecoveryCodes = await page
      .locator(".rx-codes code")
      .allTextContents();
    expect(newRecoveryCodes).toHaveLength(10);
    expect(newRecoveryCodes).not.toContain(initialRecoveryCodes[0]);
    await page.getByLabel("I saved these codes somewhere safe.").check();
    await page.getByRole("button", { name: "Finish →" }).click();

    await page.goto("/account/security");
    await page.getByRole("button", { name: "Sign out" }).click();
    await page.getByLabel("Email").fill(email);
    await page.locator('form.rx-form input[type="password"]').fill(password);
    await page.locator('form.rx-form button[type="submit"]').click();
    await expect(page).toHaveURL(/\/login\/mfa$/);
    await page
      .getByLabel("Authenticator or recovery code")
      .fill(currentTotp(replacementSecret!, 1));
    await page.getByRole("button", { name: /Verify and continue/ }).click();
    await expect(page).toHaveURL(/\/resources(?:\/|$)/);
  });

  test("unauthenticated requests cannot access or change MFA settings", async ({
    request,
  }) => {
    const status = await request.get("/api/auth/totp/status");
    expect(status.status()).toBe(403);

    const csrfResponse = await request.get("/api/auth/csrf");
    const csrf = (await csrfResponse.json()) as {
      headerName: string;
      token: string;
    };
    const disable = await request.post("/api/auth/totp/disable", {
      headers: { [csrf.headerName]: csrf.token },
      data: { currentPassword: "not-a-real-password", code: "123456" },
    });
    expect(disable.status()).toBe(403);
  });
});
