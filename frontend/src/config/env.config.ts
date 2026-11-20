export type SupportedLocale = "ar" | "en";
export type SupportedTheme = "khayamiya" | "qamariya" | "papyrus";

export interface AppEnvironmentConfig {
  readonly apiBaseUrl: string;
  readonly requestTimeoutMs: number;
  readonly defaultLocale: SupportedLocale;
  readonly defaultTheme: SupportedTheme;
  readonly useRemoteLandingApi: boolean;
}

export const ENV_CONFIG: Readonly<AppEnvironmentConfig> = Object.freeze({
  apiBaseUrl:
    process.env.REACT_APP_API_BASE_URL || "http://localhost:8080/api/v1",
  requestTimeoutMs: 8000,
  defaultLocale: "en",
  defaultTheme: "khayamiya",
  useRemoteLandingApi: process.env.REACT_APP_USE_REMOTE_LANDING === "true",
});
