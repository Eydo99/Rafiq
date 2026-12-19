import { useCallback, useEffect, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { DashboardModeToggle } from "../../components/ui/DashboardModeToggle";
import { useAppConfig } from "../../controllers/AppConfigContext";
import type { DashboardOverviewDto } from "../../models/interfaces/dashboard.dto";
import { ClassesApiService } from "../../services/ClassesApiService";
import { DashboardApiService } from "../../services/DashboardApiService";
import { getDashboardStrings } from "./dashboard.strings";
import { InsightsTab } from "./InsightsTab";
import { ManageTab } from "./ManageTab";
import { OverviewTab } from "./OverviewTab";
import { PlannerTab } from "./PlannerTab";
import styles from "./DashboardPage.module.css";

const defaultService = new DashboardApiService();
const defaultClassesService = new ClassesApiService();

type DashboardTab = "overview" | "planner" | "insights" | "manage";

function parseTab(raw: string | null): DashboardTab {
  return raw === "planner" ||
    raw === "insights" ||
    raw === "manage" ||
    raw === "overview"
    ? raw
    : "overview";
}

interface Props {
  readonly service?: DashboardApiService;
  readonly classesService?: ClassesApiService;
  readonly isAdmin?: boolean;
}

export function DashboardPage({
  service = defaultService,
  classesService = defaultClassesService,
  isAdmin = false,
}: Props) {
  const { locale, direction } = useAppConfig();
  const s = getDashboardStrings(locale);
  const location = useLocation();
  const params = new URLSearchParams(location.search);
  const rawTab = parseTab(params.get("tab"));

  const [overview, setOverview] = useState<DashboardOverviewDto | null>(null);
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

  const refreshOverview = useCallback(async () => {
    try {
      const response = await service.getOverview();
      setOverview(response);
    } catch {
      // Keep the last rendered overview; individual actions report their own errors.
    }
  }, [service]);

  useEffect(() => {
    void loadOverview();
  }, [loadOverview]);

  const canManageAny =
    overview?.courses.some((course) => course.canManage) ?? false;
  const activeTab: DashboardTab =
    rawTab === "manage" && overview !== null && !canManageAny
      ? "overview"
      : rawTab;

  const tabs: ReadonlyArray<{
    readonly id: DashboardTab;
    readonly label: string;
  }> = [
    { id: "overview", label: s.tabs.overview },
    { id: "planner", label: s.tabs.planner },
    { id: "insights", label: s.tabs.insights },
    ...(canManageAny ? [{ id: "manage" as const, label: s.tabs.manage }] : []),
  ];

  return (
    <main
      className={styles.workspace}
      dir={direction}
      aria-labelledby="dashboard-title"
    >
      <header className={styles.header}>
        <div>
          <p className={styles.eyebrow}>{s.eyebrow}</p>
          <h1 id="dashboard-title">{s.pageTitle}</h1>
          <p className={styles.subtitle}>
            {overview
              ? s.greeting(overview.displayName || s.overview.fallbackName)
              : s.pageSubtitle}
          </p>
        </div>
        <div style={{ display: "flex", gap: "0.5rem", alignItems: "center" }}>
          <Link to="/planner" className={styles.secondaryBtn}>
            {locale === "ar" ? "فتح المخطط الكامل" : "Open Full Planner"}
          </Link>
          {isAdmin ? (
            <DashboardModeToggle mode="student" locale={locale} />
          ) : null}
        </div>
      </header>

      <nav className={styles.tabs} aria-label={s.tabsLabel}>
        {tabs.map((tab) => (
          <Link
            key={tab.id}
            to={
              tab.id === "overview" ? "/dashboard" : `/dashboard?tab=${tab.id}`
            }
            aria-current={activeTab === tab.id ? "page" : undefined}
          >
            {tab.label}
          </Link>
        ))}
      </nav>

      {status === "loading" && overview === null ? (
        <div className={styles.stateCard} role="status">
          <p>{s.loading}</p>
        </div>
      ) : status === "error" && overview === null ? (
        <div className={styles.stateCard} role="alert">
          <p>{s.loadError}</p>
          <button
            type="button"
            className={styles.primaryBtn}
            onClick={() => void loadOverview()}
          >
            {s.retry}
          </button>
        </div>
      ) : overview ? (
        <>
          {activeTab === "overview" ? (
            <OverviewTab
              overview={overview}
              service={service}
              locale={locale}
              s={s}
              onRefresh={refreshOverview}
            />
          ) : null}
          {activeTab === "planner" ? (
            <PlannerTab
              service={service}
              overview={overview}
              locale={locale}
              s={s}
              onRefresh={refreshOverview}
            />
          ) : null}
          {activeTab === "insights" ? (
            <InsightsTab overview={overview} locale={locale} s={s} />
          ) : null}
          {activeTab === "manage" && canManageAny ? (
            <ManageTab
              service={service}
              classesService={classesService}
              courses={overview.courses.filter((course) => course.canManage)}
              locale={locale}
              s={s}
              onRefresh={refreshOverview}
            />
          ) : null}
        </>
      ) : null}
    </main>
  );
}
