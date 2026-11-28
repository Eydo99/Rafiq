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
 * Level 1 rule: only open the in-app viewer for same-origin PDFs.
 * Cross-origin files usually fail pdf.js's CORS fetch, so they keep
 * opening in a normal new tab / link as before.
 */
export function canPreviewInApp(href: string): boolean {
  return isPdfUrl(href) && isSameOrigin(href);
}
