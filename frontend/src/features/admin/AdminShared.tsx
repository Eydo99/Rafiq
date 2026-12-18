import type { SupportedLocale } from "../../config/env.config";
import type { AdminAuditLogDto } from "../../models/interfaces/admin.dto";
import { formatAdminDateTime } from "./adminFormat";
import type { AdminStrings } from "./admin.strings";
import styles from "./AdminPage.module.css";

export type BadgeTone = "neutral" | "success" | "warning" | "danger" | "info";

export function AdminBadge({
  tone = "neutral",
  children,
}: {
  readonly tone?: BadgeTone;
  readonly children: React.ReactNode;
}) {
  return (
    <span className={styles.badge} data-tone={tone}>
      {children}
    </span>
  );
}

export function AdminFeedback({
  tone,
  children,
}: {
  readonly tone: "success" | "error";
  readonly children: React.ReactNode;
}) {
  return (
    <p
      className={tone === "error" ? styles.errorMessage : styles.successMessage}
      role={tone === "error" ? "alert" : "status"}
    >
      {children}
    </p>
  );
}

export function AdminLoading({ label }: { readonly label: string }) {
  return (
    <div className={styles.stateCard} role="status">
      <p>{label}</p>
    </div>
  );
}

export function AdminErrorState({
  message,
  retryLabel,
  onRetry,
}: {
  readonly message: string;
  readonly retryLabel: string;
  readonly onRetry: () => void;
}) {
  return (
    <div className={styles.stateCard} role="alert">
      <p>{message}</p>
      <button type="button" className={styles.primaryBtn} onClick={onRetry}>
        {retryLabel}
      </button>
    </div>
  );
}

export function AuditLogList({
  items,
  locale,
  s,
}: {
  readonly items: ReadonlyArray<AdminAuditLogDto>;
  readonly locale: SupportedLocale;
  readonly s: AdminStrings;
}) {
  if (items.length === 0) {
    return <p className={styles.emptyText}>{s.audit.listEmpty}</p>;
  }
  return (
    <ul className={styles.itemList}>
      {items.map((entry) => (
        <li className={styles.itemCard} key={entry.id}>
          <div className={styles.itemHead}>
            <div>
              <strong className={styles.itemTitle}>{entry.summary}</strong>
              <span className={styles.itemMeta}>
                {s.audit.actorLabel}: {entry.actorUsername} ·{" "}
                {formatAdminDateTime(entry.createdAt, locale)}
              </span>
            </div>
            <AdminBadge tone="info">{entry.action}</AdminBadge>
          </div>
          <div className={styles.itemMetaRow}>
            <span>
              {s.audit.targetLabel}: {entry.targetType}
              {entry.targetId ? ` · ${entry.targetId}` : ""}
            </span>
            {entry.reason ? (
              <span>
                {s.audit.reasonLabel}: {entry.reason}
              </span>
            ) : null}
          </div>
        </li>
      ))}
    </ul>
  );
}
