export const appPaths = {
  home: "/",
  resources: "/resources",
  dashboard: "/dashboard",
  planner: "/planner",
  admin: "/admin",
  chat: "/chat",
  classes: "/classes",
  projects: "/projects",
  login: "/login",
  signup: "/signup",
} as const;

export function isAppHref(href: string): boolean {
  if (href.startsWith("#")) return href !== "#";
  if (!href.startsWith("/") || href.startsWith("//")) return false;
  const path = href.split(/[?#]/, 1)[0].replace(/\/+$/, "") || "/";
  return (
    path.startsWith(`${appPaths.classes}/`) ||
    path.startsWith(`${appPaths.projects}/`) ||
    Object.values(appPaths).some((knownPath) => knownPath === path)
  );
}

export const workspacePages = [
  { path: appPaths.dashboard, en: "Dashboard", ar: "لوحة التحكم" },
  { path: appPaths.chat, en: "Chat", ar: "الدردشة" },
  { path: appPaths.classes, en: "Classes", ar: "الصفوف" },
  { path: appPaths.projects, en: "Projects", ar: "المشاريع" },
] as const;

export function isWorkspaceHref(value: unknown): value is string {
  if (typeof value !== "string") return false;
  const [path] = value.split(/[?#]/, 1);
  return (
    path === appPaths.resources ||
    path === appPaths.planner ||
    path === appPaths.admin ||
    path.startsWith(`${appPaths.classes}/`) ||
    path.startsWith(`${appPaths.projects}/`) ||
    workspacePages.some((page) => page.path === path)
  );
}
