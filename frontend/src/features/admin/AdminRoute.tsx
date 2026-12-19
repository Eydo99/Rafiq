import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import type { SupportedLocale } from "../../config/env.config";
import type { AuthSession } from "../../services/AuthSessionService";
import { WorkspaceGate } from "../auth/WorkspaceGate";
import type { BrowserSessionStatus } from "../auth/useBrowserSession";
import { getAdminStrings } from "./admin.strings";
import styles from "./AdminPage.module.css";

interface Props {
  readonly status: BrowserSessionStatus;
  readonly account: AuthSession | null;
  readonly locale: SupportedLocale;
  readonly children: ReactNode;
}

export function AdminRoute({ status, account, locale, children }: Props) {
  const s = getAdminStrings(locale);
  const isAdmin = account?.roleCodes.includes("ADMIN") ?? false;

  return (
    <WorkspaceGate status={status} locale={locale} title={s.pageTitle}>
      {isAdmin ? (
        children
      ) : (
        <main
          className={styles.forbidden}
          dir={locale === "ar" ? "rtl" : "ltr"}
          aria-labelledby="admin-forbidden-title"
        >
          <p className={styles.eyebrow}>{s.forbidden.eyebrow}</p>
          <h1 id="admin-forbidden-title">{s.forbidden.title}</h1>
          <p className={styles.subtitle}>{s.forbidden.subtitle}</p>
          <Link className={styles.inlineLink} to="/dashboard">
            {s.forbidden.backToStudent}
          </Link>
        </main>
      )}
    </WorkspaceGate>
  );
}
