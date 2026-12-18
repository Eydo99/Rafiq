export const appPaths = {
  home: "/",
  resources: "/resources",
  dashboard: "/dashboard",
  admin: "/admin",
  chat: "/chat",
  classes: "/classes",
  communities: "/communities",
  login: "/login",
  signup: "/signup",
} as const;

export function isAppHref(href: string): boolean {
  if (href.startsWith("#")) return href !== "#";
  if (!href.startsWith("/") || href.startsWith("//")) return false;
  const path = href.split(/[?#]/, 1)[0].replace(/\/+$/, "") || "/";
  return (
    path.startsWith(`${appPaths.classes}/`) ||
    Object.values(appPaths).some((knownPath) => knownPath === path)
  );
}

export const workspacePages = [
  { path: appPaths.dashboard, en: "Dashboard", ar: "لوحة التحكم" },
  { path: appPaths.chat, en: "Chat", ar: "الدردشة" },
  { path: appPaths.classes, en: "Classes", ar: "الصفوف" },
  { path: appPaths.communities, en: "Communities", ar: "المجتمعات" },
] as const;

export function isWorkspaceHref(value: unknown): value is string {
  if (typeof value !== "string") return false;
  const [path] = value.split(/[?#]/, 1);
  return (
    path === appPaths.resources ||
    path === appPaths.admin ||
    path.startsWith(`${appPaths.classes}/`) ||
    workspacePages.some((page) => page.path === path)
  );
}
