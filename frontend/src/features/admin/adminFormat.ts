import type { SupportedLocale } from "../../config/env.config";
import { ApiNetworkError } from "../../services/HttpClient";

function intlLocale(locale: SupportedLocale): string {
  return locale === "ar" ? "ar-EG-u-nu-latn" : "en-GB";
}

export function formatAdminDateTime(
  value: string | null | undefined,
  locale: SupportedLocale,
): string {
  if (!value) return "—";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "—";
  return new Intl.DateTimeFormat(intlLocale(locale), {
    dateStyle: "medium",
    timeStyle: "short",
  }).format(date);
}

export function formatBytes(bytes: number | null | undefined): string {
  if (bytes === null || bytes === undefined || !Number.isFinite(bytes)) {
    return "—";
  }
  if (bytes < 1024) return `${bytes} B`;
  const units = ["KB", "MB", "GB", "TB"];
  let value = bytes / 1024;
  let unitIndex = 0;
  while (value >= 1024 && unitIndex < units.length - 1) {
    value /= 1024;
    unitIndex += 1;
  }
  const formatted = value.toFixed(value >= 10 ? 0 : 1).replace(/\.0$/, "");
  return `${formatted} ${units[unitIndex]}`;
}

/**
 * Surfaces a server validation/conflict message when Spring returns one,
 * otherwise falls back to the localized generic action error.
 */
export function adminErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiNetworkError && error.responseBody) {
    const body = error.responseBody as Record<string, unknown>;
    for (const key of ["message", "detail", "title", "error"]) {
      const value = body[key];
      if (typeof value === "string" && value.trim()) return value.trim();
    }
  }
  return fallback;
}
