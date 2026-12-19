import type { ReactNode } from "react";
import { Link, useLocation } from "react-router-dom";
import type { SupportedLocale } from "../../config/env.config";
import styles from "../../RouteNotice.module.css";
import type { BrowserSessionStatus } from "./useBrowserSession";

interface Props {
  readonly status: BrowserSessionStatus;
  readonly title: string;
  readonly locale: SupportedLocale;
  readonly children: ReactNode;
}

export function WorkspaceGate({ status, title, locale, children }: Props) {
  const { pathname, search } = useLocation();
  const arabic = locale === "ar";
  if (status === "signed-in") return <>{children}</>;

  return (
    <main className={styles.notice}>
      <h1>{title}</h1>
      {status === "loading" ? (
        <p role="status">
          {arabic ? "جارٍ تحميل مساحة العمل…" : "Loading your workspace…"}
        </p>
      ) : status === "error" ? (
        <p role="status">
          {arabic
            ? "لا توجد بيانات لعرضها الآن."
            : "No workspace data to show right now."}
        </p>
      ) : (
        <p>
          <Link
            to="/login"
            state={{ next: pathname.replace(/\/+$/, "") + search }}
          >
            {arabic ? "سجّل الدخول للمتابعة" : "Log in to continue"}
          </Link>
        </p>
      )}
    </main>
  );
}
