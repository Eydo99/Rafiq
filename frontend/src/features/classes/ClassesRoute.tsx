import type { ReactNode } from "react";
import { useLocation } from "react-router-dom";
import type { SupportedLocale } from "../../config/env.config";
import { WorkspaceGate } from "../auth/WorkspaceGate";
import type { BrowserSessionStatus } from "../auth/useBrowserSession";

interface Props {
  readonly status: BrowserSessionStatus;
  readonly locale: SupportedLocale;
  readonly children: ReactNode;
}

export function ClassesRoute({ status, locale, children }: Props) {
  const { search } = useLocation();
  if (
    process.env.NODE_ENV === "development" &&
    new URLSearchParams(search).get("preview") === "1"
  ) {
    return <>{children}</>;
  }
  return (
    <WorkspaceGate
      status={status}
      locale={locale}
      title={locale === "ar" ? "الصفوف" : "Classes"}
    >
      {children}
    </WorkspaceGate>
  );
}
