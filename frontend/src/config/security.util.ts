const RELATIVE_URL_BASE = "https://relative.invalid";
const ALLOWED_PROTOCOLS = new Set(["http:", "https:", "mailto:"]);

export function sanitizeHref(href: string): string {
  const value = href.trim();
  // Reject embedded control characters before the URL parser normalizes them.
  // eslint-disable-next-line no-control-regex
  if (!value || /[\x00-\x1f\x7f\\]/.test(value) || value.startsWith("//")) {
    return "#";
  }

  try {
    const url = new URL(value, RELATIVE_URL_BASE);
    return ALLOWED_PROTOCOLS.has(url.protocol) ? value : "#";
  } catch {
    return "#";
  }
}

export function isExternalHref(href: string): boolean {
  const safeHref = sanitizeHref(href);
  return /^https?:\/\//i.test(safeHref);
}
