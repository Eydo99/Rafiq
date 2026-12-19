import { ENV_CONFIG } from "../../config/env.config";

/** True when the URL's path ends in .pdf (query strings and hashes are ignored). */
export function isPdfUrl(href: string): boolean {
  try {
    const url = new URL(href, window.location.origin);
    return url.pathname.toLowerCase().endsWith(".pdf");
  } catch {
    return false;
  }
}

/** True for app-relative paths and URLs on the same origin as the app. */
export function isSameOrigin(href: string): boolean {
  try {
    return (
      new URL(href, window.location.origin).origin === window.location.origin
    );
  } catch {
    return false;
  }
}

/**
 * Same-origin PDFs can be loaded by the viewer directly. Cross-origin files
 * usually fail pdf.js's CORS fetch, so they are not previewed this way.
 */
export function canPreviewInApp(href: string): boolean {
  return isPdfUrl(href) && isSameOrigin(href);
}

/** True for https links on Google Drive / Docs, which the backend can fetch. */
export function isGoogleFileUrl(href: string): boolean {
  try {
    const url = new URL(href);
    return (
      url.protocol === "https:" &&
      (url.hostname === "drive.google.com" ||
        url.hostname === "docs.google.com")
    );
  } catch {
    return false;
  }
}

/** The backend endpoint that serves (and caches) a resource's PDF. */
export function resourceFileUrl(resourceId: string): string {
  const base = ENV_CONFIG.apiBaseUrl.replace(/\/+$/, "");
  return `${base}/resources/${encodeURIComponent(resourceId)}/file`;
}

/**
 * The URL the in-app viewer should load for a link, or null when the link
 * should just open normally.
 */
export function resolvePreviewUrl(
  href: string,
  resourceId?: string,
): string | null {
  if (canPreviewInApp(href)) return href;
  if (resourceId && isGoogleFileUrl(href)) return resourceFileUrl(resourceId);
  return null;
}
