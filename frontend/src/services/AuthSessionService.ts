import { ENV_CONFIG } from "../config/env.config";
import { HttpClient } from "./HttpClient";

interface CsrfResponse {
  readonly headerName: string;
  readonly token: string;
}

interface SessionResponse {
  readonly userId: string;
  readonly username: string;
  readonly roleCodes: readonly string[];
}

export class AuthSessionService {
  constructor(private readonly http = new HttpClient(ENV_CONFIG.authBaseUrl)) {}

  getSession(): Promise<SessionResponse> {
    return this.http.get<SessionResponse>("/session");
  }

  async login(email: string, password: string): Promise<void> {
    await this.http.post<void>(
      "/login",
      { email, password },
      await this.csrfHeaders(),
    );
  }

  async csrfHeaders(): Promise<Record<string, string>> {
    const { headerName, token } = await this.http.get<CsrfResponse>("/csrf");
    return { [headerName]: token };
  }
}
