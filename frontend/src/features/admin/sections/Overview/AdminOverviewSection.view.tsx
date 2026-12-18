import { useCallback, useEffect, useState } from "react";
import type { SupportedLocale } from "../../../../config/env.config";
import type { AdminOverviewDto } from "../../../../models/interfaces/admin.dto";
import type { AdminApiService } from "../../../../services/AdminApiService";
import { formatBytes } from "../../adminFormat";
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

export function AdminOverviewSection({ service, locale, s }: Props) {
  const [overview, setOverview] = useState<AdminOverviewDto | null>(null);
  const [status, setStatus] = useState<"loading" | "ready" | "error">(
    "loading",
  );

  const loadOverview = useCallback(async () => {
    setStatus("loading");
    try {
      const response = await service.getOverview();
      setOverview(response);
      setStatus("ready");
    } catch {
      setStatus("error");
    }
  }, [service]);

  useEffect(() => {
    void loadOverview();
  }, [loadOverview]);

  if (status === "loading" && overview === null) {
    return <AdminLoading label={s.loading} />;
  }
  if (status === "error" && overview === null) {
    return (
      <AdminErrorState
        message={s.loadError}
        retryLabel={s.retry}
        onRetry={() => void loadOverview()}
      />
    );
  }
  if (!overview) return null;

  const metrics: ReadonlyArray<{
    readonly id: string;
    readonly label: string;
    readonly value: string | number;
  }> = [
    {
      id: "totalUsers",
      label: s.overview.totalUsers,
      value: overview.metrics.totalUsers,
    },
    {
      id: "adminCount",
      label: s.overview.adminCount,
      value: overview.metrics.adminCount,
    },
    {
      id: "mfaEnabledUsers",
      label: s.overview.mfaEnabledUsers,
      value: overview.metrics.mfaEnabledUsers,
    },
    {
      id: "totalCourses",
      label: s.overview.totalCourses,
      value: overview.metrics.totalCourses,
    },
    {
      id: "activeCourses",
      label: s.overview.activeCourses,
      value: overview.metrics.activeCourses,
    },
    {
      id: "pendingEnrollmentRequests",
      label: s.overview.pendingEnrollmentRequests,
      value: overview.metrics.pendingEnrollmentRequests,
    },
    {
      id: "totalResources",
      label: s.overview.totalResources,
      value: overview.metrics.totalResources,
    },
    {
      id: "unreleasedResources",
      label: s.overview.unreleasedResources,
      value: overview.metrics.unreleasedResources,
    },
    {
      id: "cachedPdfCount",
      label: s.overview.cachedPdfCount,
      value: overview.metrics.cachedPdfCount,
    },
    {
      id: "cachedPdfBytes",
      label: s.overview.cachedPdfBytes,
      value: formatBytes(overview.metrics.cachedPdfBytes),
    },
    {
      id: "openChatReports",
      label: s.overview.openChatReports,
      value: overview.metrics.openChatReports,
    },
    {
      id: "activeChatMutes",
      label: s.overview.activeChatMutes,
      value: overview.metrics.activeChatMutes,
    },
    {
      id: "lockedChatRooms",
      label: s.overview.lockedChatRooms,
      value: overview.metrics.lockedChatRooms,
    },
    {
      id: "studyMinutesLast7Days",
      label: s.overview.studyMinutesLast7Days,
      value: s.overview.minutes(overview.metrics.studyMinutesLast7Days),
    },
  ];

  return (
    <div className={styles.tabStack}>
      <section
        className={styles.panel}
        aria-labelledby="admin-metrics-heading"
      >
        <div className={styles.panelHead}>
          <h2 id="admin-metrics-heading">{s.overview.metricsHeading}</h2>
          <span className={styles.mutedText}>{s.overview.metricsHint}</span>
        </div>
        <dl className={styles.metricsGrid}>
          {metrics.map((metric) => (
            <div className={styles.metricCard} key={metric.id}>
              <dt>{metric.label}</dt>
              <dd>{metric.value}</dd>
            </div>
          ))}
        </dl>
      </section>

      <section className={styles.panel} aria-labelledby="admin-recent-audit">
        <div className={styles.panelHead}>
          <h2 id="admin-recent-audit">{s.overview.recentAuditHeading}</h2>
          <span className={styles.mutedText}>{s.overview.recentAuditHint}</span>
        </div>
        <AuditLogList
          items={overview.recentAuditLogs}
          locale={locale}
          s={s}
        />
      </section>
    </div>
  );
}
