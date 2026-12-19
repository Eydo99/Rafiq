import { useLocation } from "react-router-dom";
import type { SupportedLocale } from "../../config/env.config";
import { WorkspaceGate } from "../auth/WorkspaceGate";
import type { BrowserSessionStatus } from "../auth/useBrowserSession";
import { ResourcesPage } from "./ResourcesPage.view";
import { getResourceTab } from "./resourceNavigation";

interface Props {
  readonly status: BrowserSessionStatus;
  readonly locale: SupportedLocale;
}

export function ResourcesRoute({ status, locale }: Props) {
  const { search } = useLocation();
  const page = <ResourcesPage key={getResourceTab(search)} locale={locale} />;
  if (
    process.env.NODE_ENV === "development" &&
    new URLSearchParams(search).get("preview") === "1"
  ) {
    return page;
  }
  return (
    <WorkspaceGate
      status={status}
      locale={locale}
      title={locale === "ar" ? "المذاكرة" : "Study"}
    >
      {page}
    </WorkspaceGate>
  );
}
