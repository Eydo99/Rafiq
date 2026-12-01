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

/** Convert a Google Drive file link to its embeddable preview. */
export function drivePreviewUrl(href: string): string | null {
  try {
    const url = new URL(href);
    if (url.origin !== "https://drive.google.com") return null;
    const match = url.pathname.match(
      /^\/file\/d\/([A-Za-z0-9_-]+)\/(?:view|preview)\/?$/,
    );
    if (!match) return null;
    const preview = new URL(
      `https://drive.google.com/file/d/${match[1]}/preview`,
    );
    const resourceKey = url.searchParams.get("resourcekey");
    if (resourceKey) preview.searchParams.set("resourcekey", resourceKey);
    return preview.href;
  } catch {
    return null;
  }
}

export function canPreviewInApp(href: string): boolean {
  return (
    (isPdfUrl(href) && isSameOrigin(href)) || drivePreviewUrl(href) !== null
  );
}
