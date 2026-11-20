export const appPaths = {
  home: "/",
  resources: "/resources",
  login: "/login",
  signup: "/signup",
} as const;

export function isAppHref(href: string): boolean {
  if (href.startsWith("#")) return href !== "#";
  if (!href.startsWith("/") || href.startsWith("//")) return false;
  const path = href.split(/[?#]/, 1)[0].replace(/\/+$/, "") || "/";
  return Object.values(appPaths).some((knownPath) => knownPath === path);
}
