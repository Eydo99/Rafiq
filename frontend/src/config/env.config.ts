export type SupportedLocale = "ar" | "en";
export type SupportedTheme = "khayamiya" | "qamariya" | "papyrus";

export interface AppEnvironmentConfig {
  readonly apiBaseUrl: string;
  readonly authBaseUrl: string;
  readonly requestTimeoutMs: number;
  readonly defaultLocale: SupportedLocale;
  readonly defaultTheme: SupportedTheme;
  readonly useRemoteLandingApi: boolean;
}

const apiBaseUrl = process.env.REACT_APP_API_BASE_URL || "/api/v1";

export const ENV_CONFIG: Readonly<AppEnvironmentConfig> = Object.freeze({
  apiBaseUrl,
  authBaseUrl:
    process.env.REACT_APP_AUTH_BASE_URL ||
    apiBaseUrl.replace(/\/v1\/?$/, "") + "/auth",
  requestTimeoutMs: 8000,
  defaultLocale: "en",
  defaultTheme: "khayamiya",
  useRemoteLandingApi: process.env.REACT_APP_USE_REMOTE_LANDING === "true",
});
