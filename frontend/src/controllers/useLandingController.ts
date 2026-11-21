import { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { isAppHref } from "../routing/appPaths";
import { SupportedLocale } from "../config/env.config";
import { sanitizeHref } from "../config/security.util";
import { LANDING_CONTENT_BY_LOCALE } from "../models/landing.data";
import {
  LandingDomainModel,
  LandingPageModel,
} from "../models/LandingDomainModel";
import { LandingApiService } from "../services/LandingApiService";
import { useAppConfig } from "./AppConfigContext";

export interface LandingControllerState {
  readonly model: LandingPageModel;
  readonly isLoading: boolean;
  readonly error: string | null;
  readonly locale: SupportedLocale;
  readonly direction: "ltr" | "rtl";
  readonly isDark: boolean;
  readonly isSwitchingTheme: boolean;
  readonly toggleLocale: () => void;
  readonly toggleTheme: () => void;
  readonly scrollToSection: (targetHref: string) => void;
}

export function useLandingController(
  apiService?: LandingApiService,
): LandingControllerState {
  const {
    locale,
    direction,
    isDark,
    isSwitchingTheme,
    toggleLocale,
    toggleTheme,
  } = useAppConfig();

  const service = useMemo(
    () => apiService ?? new LandingApiService(),
    [apiService],
  );

  const initialModel = useMemo(
    () =>
      LandingDomainModel.fromApiDto(
        LANDING_CONTENT_BY_LOCALE[locale] ?? LANDING_CONTENT_BY_LOCALE.en,
      ),
    [locale],
  );

  const [model, setModel] = useState<LandingPageModel>(initialModel);
  const [isLoading, setIsLoading] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let isCancelled = false;
    setIsLoading(true);
    setError(null);

    service
      .fetchLandingPage(locale)
      .then((nextModel) => {
        if (!isCancelled) {
          setModel(nextModel);
          setIsLoading(false);
        }
      })
      .catch((err: unknown) => {
        if (!isCancelled) {
          const fallback = LandingDomainModel.fromApiDto(
            LANDING_CONTENT_BY_LOCALE[locale] ?? LANDING_CONTENT_BY_LOCALE.en,
          );
          setModel(fallback);
          setError(
            err instanceof Error
              ? err.message
              : "Unable to load landing page content",
          );
          setIsLoading(false);
        }
      });

    return () => {
      isCancelled = true;
    };
  }, [locale, service]);

  const navigate = useNavigate();
  const scrollToSection = useCallback(
    (targetHref: string) => {
      const safeHref = sanitizeHref(targetHref);
      if (safeHref === "#") return;
      if (isAppHref(safeHref)) {
        navigate(safeHref);
      } else {
        window.location.assign(safeHref);
      }
    },
    [navigate],
  );

  return {
    model,
    isLoading,
    error,
    locale,
    direction,
    isDark,
    isSwitchingTheme,
    toggleLocale,
    toggleTheme,
    scrollToSection,
  };
}
