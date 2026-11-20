import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import {
  ENV_CONFIG,
  SupportedLocale,
  SupportedTheme,
} from "../config/env.config";

const THEME_STORAGE_KEY = "rafiq-theme";
const LOCALE_STORAGE_KEY = "rafiq-locale";
const SHUTTER_MIDPOINT_MS = 350;
const SHUTTER_DURATION_MS = 700;

export interface AppConfigContextValue {
  readonly locale: SupportedLocale;
  readonly direction: "ltr" | "rtl";
  readonly theme: SupportedTheme;
  readonly isDark: boolean;
  readonly isSwitchingTheme: boolean;
  readonly setLocale: (nextLocale: SupportedLocale) => void;
  readonly toggleLocale: () => void;
  readonly setTheme: (nextTheme: SupportedTheme) => void;
  readonly toggleTheme: () => void;
}

const AppConfigContext = createContext<AppConfigContextValue | undefined>(
  undefined,
);

function readInitialTheme(): SupportedTheme {
  try {
    const stored = window.localStorage.getItem(THEME_STORAGE_KEY);
    if (stored === "night" || stored === "qamariya") {
      return "qamariya";
    }
    if (stored === "day" || stored === "khayamiya") {
      return "khayamiya";
    }
  } catch {
    /* localStorage can be unavailable in restricted contexts */
  }
  return ENV_CONFIG.defaultTheme;
}

function readInitialLocale(): SupportedLocale {
  try {
    const stored = window.localStorage.getItem(LOCALE_STORAGE_KEY);
    if (stored === "ar" || stored === "en") {
      return stored;
    }
  } catch {
    /* localStorage can be unavailable in restricted contexts */
  }
  return ENV_CONFIG.defaultLocale;
}

export const AppConfigProvider: React.FC<{
  readonly children: React.ReactNode;
}> = ({ children }) => {
  const [locale, setLocaleState] = useState<SupportedLocale>(readInitialLocale);
  const [theme, setThemeState] = useState<SupportedTheme>(readInitialTheme);
  const [isSwitchingTheme, setIsSwitchingTheme] = useState<boolean>(false);
  const timersRef = useRef<number[]>([]);

  const direction: "ltr" | "rtl" = locale === "ar" ? "rtl" : "ltr";
  const isDark = theme === "qamariya";

  useEffect(() => {
    try {
      window.localStorage.setItem(
        THEME_STORAGE_KEY,
        isDark ? "night" : "day",
      );
    } catch {
      /* ignore storage errors */
    }
    document.documentElement.setAttribute("data-theme", theme);
  }, [theme, isDark]);

  useEffect(() => {
    try {
      window.localStorage.setItem(LOCALE_STORAGE_KEY, locale);
    } catch {
      /* ignore storage errors */
    }
    document.documentElement.lang = locale;
    document.documentElement.dir = direction;
  }, [locale, direction]);

  useEffect(() => {
    const activeTimers = timersRef.current;
    return () => {
      activeTimers.forEach((timerId) => window.clearTimeout(timerId));
    };
  }, []);

  const setLocale = useCallback((nextLocale: SupportedLocale) => {
    setLocaleState(nextLocale);
  }, []);

  const toggleLocale = useCallback(() => {
    setLocaleState((prev) => (prev === "en" ? "ar" : "en"));
  }, []);

  const setTheme = useCallback((nextTheme: SupportedTheme) => {
    setThemeState(nextTheme);
  }, []);

  const toggleTheme = useCallback(() => {
    if (isSwitchingTheme) {
      return;
    }
    setIsSwitchingTheme(true);
    const midpointTimer = window.setTimeout(() => {
      setThemeState((prev) =>
        prev === "qamariya" ? "khayamiya" : "qamariya",
      );
    }, SHUTTER_MIDPOINT_MS);
    const endTimer = window.setTimeout(() => {
      setIsSwitchingTheme(false);
    }, SHUTTER_DURATION_MS);

    timersRef.current = [midpointTimer, endTimer];
  }, [isSwitchingTheme]);

  const contextValue = useMemo<AppConfigContextValue>(
    () => ({
      locale,
      direction,
      theme,
      isDark,
      isSwitchingTheme,
      setLocale,
      toggleLocale,
      setTheme,
      toggleTheme,
    }),
    [
      locale,
      direction,
      theme,
      isDark,
      isSwitchingTheme,
      setLocale,
      toggleLocale,
      setTheme,
      toggleTheme,
    ],
  );

  return (
    <AppConfigContext.Provider value={contextValue}>
      {children}
    </AppConfigContext.Provider>
  );
};

export function useAppConfig(): AppConfigContextValue {
  const context = useContext(AppConfigContext);
  if (!context) {
    throw new Error("useAppConfig must be used within an AppConfigProvider");
  }
  return context;
}
