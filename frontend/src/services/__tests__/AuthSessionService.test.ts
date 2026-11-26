/// <reference types="jest" />
import { AuthSessionService } from "../AuthSessionService";
import { HttpClient } from "../HttpClient";

describe("AuthSessionService", () => {
  it("uses the CSRF token when submitting credentials and reports MFA challenge", async () => {
    const http = {
      get: jest
        .fn()
        .mockResolvedValue({ headerName: "X-CSRF-TOKEN", token: "csrf-value" }),
      post: jest.fn().mockResolvedValue({ status: "MFA_REQUIRED" }),
    } as unknown as HttpClient;
    const service = new AuthSessionService(http);

    await expect(
      service.login("person@example.test", "password-value"),
    ).resolves.toBe("mfa-required");

    expect(http.get).toHaveBeenCalledWith("/csrf");
    expect(http.post).toHaveBeenCalledWith(
      "/login",
      { email: "person@example.test", password: "password-value" },
      { "X-CSRF-TOKEN": "csrf-value" },
    );
  });

  it("treats a successful login response without an MFA challenge as authenticated", async () => {
    const http = {
      get: jest
        .fn()
        .mockResolvedValue({ headerName: "X-CSRF-TOKEN", token: "csrf-value" }),
      post: jest.fn().mockResolvedValue(undefined),
    } as unknown as HttpClient;
    const service = new AuthSessionService(http);

    await expect(
      service.login("person@example.test", "password-value"),
    ).resolves.toBe("authenticated");
  });

  it("sends MFA verification and signup requests with CSRF protection", async () => {
    const http = {
      get: jest
        .fn()
        .mockResolvedValue({ headerName: "X-CSRF-TOKEN", token: "csrf-value" }),
      post: jest.fn().mockResolvedValue(undefined),
    } as unknown as HttpClient;
    const service = new AuthSessionService(http);

    await service.verifyMfa("123456");
    await service.signup("person@example.test", "person_1", "password-value");

    expect(http.post).toHaveBeenNthCalledWith(
      1,
      "/login/mfa/verify",
      { code: "123456" },
      { "X-CSRF-TOKEN": "csrf-value" },
    );
    expect(http.post).toHaveBeenNthCalledWith(
      2,
      "/signup",
      {
        email: "person@example.test",
        username: "person_1",
        password: "password-value",
      },
      { "X-CSRF-TOKEN": "csrf-value" },
    );
  });

  it("loads TOTP status and posts proof-checked disable request", async () => {
    const http = {
      get: jest
        .fn()
        .mockResolvedValueOnce({ enabled: true })
        .mockResolvedValueOnce({
          headerName: "X-CSRF-TOKEN",
          token: "csrf-value",
        }),
      post: jest.fn().mockResolvedValue(undefined),
    } as unknown as HttpClient;
    const service = new AuthSessionService(http);

    await expect(service.getTotpStatus()).resolves.toEqual({ enabled: true });
    await service.disableTotp("password-value", "unused-recovery-code-value");

    expect(http.get).toHaveBeenNthCalledWith(1, "/totp/status");
    expect(http.post).toHaveBeenCalledWith(
      "/totp/disable",
      { currentPassword: "password-value", code: "unused-recovery-code-value" },
      { "X-CSRF-TOKEN": "csrf-value" },
    );
  });
});
