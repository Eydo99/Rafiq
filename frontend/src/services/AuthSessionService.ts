import { ENV_CONFIG } from "../config/env.config";
import { clearChatCache } from "../features/chat/chatCache";
import { invalidateAllApiCaches } from "./ApiCache";
import { HttpClient } from "./HttpClient";

interface CsrfResponse {
  readonly headerName: string;
  readonly token: string;
}

export interface GoogleSignupDetails {
  readonly authorizationUrl: string | null;
  readonly email: string | null;
}

export interface AuthSession {
  readonly userId: string;
  readonly username: string;
  readonly roleCodes: readonly string[];
}

export interface EnrollmentSetup {
  readonly provisioningUri: string;
  readonly expirationTime: string;
}

export interface RecoveryCodesResponse {
  readonly recoveryCodes: readonly string[];
}

export type LoginResult =
  "authenticated" | "mfa-required" | "mfa-enrollment-required";

export class AuthSessionService {
  constructor(private readonly http = new HttpClient(ENV_CONFIG.authBaseUrl)) {}

  getSession(): Promise<AuthSession> {
    return this.http.get<AuthSession>("/session");
  }

  async login(email: string, password: string): Promise<LoginResult> {
    const response = await this.http.post<{ status?: string } | void>(
      "/login",
      { email, password },
      await this.csrfHeaders(),
    );
    if (response?.status === "MFA_REQUIRED") return "mfa-required";
    if (response?.status === "MFA_ENROLLMENT_REQUIRED") {
      return "mfa-enrollment-required";
    }
    invalidateAllApiCaches();
    return "authenticated";
  }

  async startRequiredMfaEnrollment(
    currentPassword: string,
  ): Promise<EnrollmentSetup> {
    return this.http.post<EnrollmentSetup>(
      "/login/mfa/enrollment/start",
      { currentPassword },
      await this.csrfHeaders(),
    );
  }

  async startGoogleRequiredMfaEnrollment(): Promise<EnrollmentSetup> {
    return this.http.post<EnrollmentSetup>(
      "/login/mfa/enrollment/start/google",
      {},
      await this.csrfHeaders(),
    );
  }

  async confirmRequiredMfaEnrollment(
    code: string,
  ): Promise<RecoveryCodesResponse> {
    return this.http.post<RecoveryCodesResponse>(
      "/login/mfa/enrollment/confirm",
      { code },
      await this.csrfHeaders(),
    );
  }

  async verifyMfa(code: string): Promise<void> {
    await this.http.post<void>(
      "/login/mfa/verify",
      { code },
      await this.csrfHeaders(),
    );
    invalidateAllApiCaches();
  }

  getGoogleSignup(): Promise<GoogleSignupDetails> {
    return this.http.get<GoogleSignupDetails>("/signup/google");
  }

  async linkGoogleAccount(): Promise<void> {
    await this.http.post<void>("/google/link", {}, await this.csrfHeaders());
  }

  async signup(
    email: string,
    username: string,
    password: string,
  ): Promise<void> {
    await this.http.post<void>(
      "/signup",
      { email, username, password },
      await this.csrfHeaders(),
    );
  }

  async resendSignupCode(email: string): Promise<void> {
    await this.http.post<void>(
      "/signup/resend",
      { email },
      await this.csrfHeaders(),
    );
  }

  async verifySignupCode(email: string, code: string): Promise<void> {
    await this.http.post<void>(
      "/signup/verify",
      { email, code },
      await this.csrfHeaders(),
    );
  }

  async logout(): Promise<void> {
    await this.http.post<void>("/logout", {}, await this.csrfHeaders());
    invalidateAllApiCaches();
    clearChatCache();
  }

  async getTotpStatus(): Promise<{ enabled: boolean }> {
    return this.http.get<{ enabled: boolean }>("/totp/status");
  }

  async startTotpEnrollment(currentPassword: string): Promise<EnrollmentSetup> {
    return this.http.post<EnrollmentSetup>(
      "/totp/enrollment/start",
      { currentPassword },
      await this.csrfHeaders(),
    );
  }

  async confirmTotpEnrollment(code: string): Promise<RecoveryCodesResponse> {
    return this.http.post<RecoveryCodesResponse>(
      "/totp/enrollment/confirm",
      { code },
      await this.csrfHeaders(),
    );
  }

  async regenerateRecoveryCodes(
    currentPassword: string,
    code: string,
  ): Promise<RecoveryCodesResponse> {
    return this.http.post<RecoveryCodesResponse>(
      "/totp/recovery-codes/regenerate",
      { currentPassword, code },
      await this.csrfHeaders(),
    );
  }

  async startTotpReplacement(
    currentPassword: string,
    code: string,
  ): Promise<EnrollmentSetup> {
    return this.http.post<EnrollmentSetup>(
      "/totp/enrollment/replacement/start",
      { currentPassword, code },
      await this.csrfHeaders(),
    );
  }

  async confirmTotpReplacement(code: string): Promise<RecoveryCodesResponse> {
    return this.http.post<RecoveryCodesResponse>(
      "/totp/enrollment/replacement/confirm",
      { code },
      await this.csrfHeaders(),
    );
  }

  async disableTotp(currentPassword: string, code: string): Promise<void> {
    await this.http.post<void>(
      "/totp/disable",
      { currentPassword, code },
      await this.csrfHeaders(),
    );
  }

  async csrfHeaders(): Promise<Record<string, string>> {
    const { headerName, token } = await this.http.get<CsrfResponse>("/csrf");
    return { [headerName]: token };
  }
}
