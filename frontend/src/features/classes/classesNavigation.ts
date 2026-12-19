export const classTabs = [
  "overview",
  "projects",
  "resources",
  "about",
] as const;

export type ClassTab = (typeof classTabs)[number];

export function getClassTab(search: string): ClassTab {
  const selected = new URLSearchParams(search).get("tab");
  return classTabs.find((tab) => tab === selected) ?? "overview";
}

export function classWorkspaceHref(
  courseId: string,
  tab: ClassTab = "overview",
): string {
  const params = new URLSearchParams();
  if (tab !== "overview") params.set("tab", tab);
  if (
    process.env.NODE_ENV === "development" &&
    typeof window !== "undefined" &&
    new URLSearchParams(window.location.search).get("preview") === "1"
  ) {
    params.set("preview", "1");
  }
  const query = params.toString();
  const base = `/classes/${encodeURIComponent(courseId)}`;
  return query ? `${base}?${query}` : base;
}

export function classesIndexHref(): string {
  if (
    process.env.NODE_ENV === "development" &&
    typeof window !== "undefined" &&
    new URLSearchParams(window.location.search).get("preview") === "1"
  ) {
    return "/classes?preview=1";
  }
  return "/classes";
}
