import type { ResourceSummaryDto } from "../../models/interfaces/resources.dto";

export const resourceTabs = [
  { id: "overview", label: "Overview" },
  { id: "sheets", label: "Sheets & Labs" },
  { id: "study-room", label: "Study Room" },
  { id: "saved", label: "Saved" },
] as const;

export type ResourceTab = (typeof resourceTabs)[number]["id"];

export function getResourceTab(): ResourceTab {
  const selected = new URLSearchParams(window.location.search).get("tab");
  return resourceTabs.find(({ id }) => id === selected)?.id ?? "overview";
}

export function resourceHref(tab: ResourceTab, resourceId?: string): string {
  const params = new URLSearchParams();
  if (tab !== "overview") params.set("tab", tab);
  if (
    process.env.NODE_ENV === "development" &&
    new URLSearchParams(window.location.search).get("preview") === "1"
  ) {
    params.set("preview", "1");
  }
  if (resourceId !== undefined) params.set("resource", resourceId);
  const query = params.toString();
  return query ? `/resources?${query}` : "/resources";
}

export function resourceDetailHref(resource: ResourceSummaryDto): string {
  const tab =
    resource.kind === "sheet" || resource.kind === "lab"
      ? "sheets"
      : "study-room";
  return resourceHref(tab, resource.id);
}
