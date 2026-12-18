import { useCallback, useEffect, useState } from "react";
import type { SupportedLocale } from "../../../../config/env.config";
import type { AdminAuditLogDto } from "../../../../models/interfaces/admin.dto";
import type { AdminApiService } from "../../../../services/AdminApiService";
import type { AdminStrings } from "../../admin.strings";
import {
  AdminErrorState,
  AdminLoading,
  AuditLogList,
} from "../../AdminShared";
import styles from "../../AdminPage.module.css";

interface Props {
  readonly service: AdminApiService;
  readonly locale: SupportedLocale;
  readonly s: AdminStrings;
}

const LIMIT_OPTIONS = [25, 50, 100, 200] as const;

export function AdminAuditSection({ service, locale, s }: Props) {
  const [logs, setLogs] = useState<ReadonlyArray<AdminAuditLogDto>>([]);
  const [status, setStatus] = useState<"loading" | "ready" | "error">(
    "loading",
  );
  const [actionFilter, setActionFilter] = useState("");
  const [limit, setLimit] = useState<number>(50);

  const loadLogs = useCallback(
    async (action: string, entryLimit: number) => {
      setStatus("loading");
      try {
        const response = await service.listAuditLogs({
          action: action || undefined,
          limit: entryLimit,
        });
        setLogs(response.items);
        setStatus("ready");
      } catch {
        setStatus("error");
      }
    },
    [service],
  );

  useEffect(() => {
    void loadLogs("", 50);
  }, [loadLogs]);

  function handleFilter(event: React.FormEvent) {
    event.preventDefault();
    void loadLogs(actionFilter.trim(), limit);
  }

  return (
    <div className={styles.tabStack}>
      <section className={styles.panel} aria-labelledby="admin-audit-heading">
        <div className={styles.panelHead}>
          <div>
            <h2 id="admin-audit-heading">{s.audit.heading}</h2>
            <p className={styles.panelDescription}>{s.audit.subtitle}</p>
          </div>
        </div>

        <form className={styles.toolbar} onSubmit={handleFilter}>
          <label className={styles.field}>
            {s.audit.actionFilterLabel}
            <input
              value={actionFilter}
              placeholder={s.audit.actionFilterPlaceholder}
              onChange={(event) => setActionFilter(event.target.value)}
            />
          </label>
          <label className={styles.field}>
            {s.audit.limitLabel}
            <select
              className="themed-select"
              value={limit}
              onChange={(event) => setLimit(Number(event.target.value))}
            >
              {LIMIT_OPTIONS.map((option) => (
                <option key={option} value={option}>
                  {option}
                </option>
              ))}
            </select>
          </label>
          <div className={styles.fieldActions}>
            <button type="submit" className={styles.primaryBtn}>
              {s.apply}
            </button>
          </div>
        </form>

        {status === "loading" ? (
          <AdminLoading label={s.loading} />
        ) : status === "error" ? (
          <AdminErrorState
            message={s.loadError}
            retryLabel={s.retry}
            onRetry={() => void loadLogs(actionFilter.trim(), limit)}
          />
        ) : (
          <AuditLogList items={logs} locale={locale} s={s} />
        )}
      </section>
    </div>
  );
}
