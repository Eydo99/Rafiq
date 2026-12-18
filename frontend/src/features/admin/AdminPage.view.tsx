import { Link, useLocation } from "react-router-dom";
import { DashboardModeToggle } from "../../components/ui/DashboardModeToggle";
import { useAppConfig } from "../../controllers/AppConfigContext";
import { AdminApiService } from "../../services/AdminApiService";
import { getAdminStrings } from "./admin.strings";
import { AdminAuditSection } from "./sections/Audit/AdminAuditSection.view";
import { AdminClassesSection } from "./sections/Classes/AdminClassesSection.view";
import { AdminModerationSection } from "./sections/Moderation/AdminModerationSection.view";
import { AdminOverviewSection } from "./sections/Overview/AdminOverviewSection.view";
import { AdminRequestsSection } from "./sections/Requests/AdminRequestsSection.view";
import { AdminResourcesSection } from "./sections/Resources/AdminResourcesSection.view";
import { AdminUsersSection } from "./sections/Users/AdminUsersSection.view";
import styles from "./AdminPage.module.css";

const defaultService = new AdminApiService();

type AdminTab =
  | "overview"
  | "users"
  | "classes"
  | "requests"
  | "resources"
  | "moderation"
  | "audit";

const TAB_IDS: ReadonlyArray<AdminTab> = [
  "overview",
  "users",
  "classes",
  "requests",
  "resources",
  "moderation",
  "audit",
];

function parseTab(raw: string | null): AdminTab {
  return raw && (TAB_IDS as ReadonlyArray<string>).includes(raw)
    ? (raw as AdminTab)
    : "overview";
}

interface Props {
  readonly service?: AdminApiService;
}

export function AdminPage({ service = defaultService }: Props) {
  const { locale, direction } = useAppConfig();
  const s = getAdminStrings(locale);
  const location = useLocation();
  const params = new URLSearchParams(location.search);
  const activeTab = parseTab(params.get("tab"));

  return (
    <main
      className={styles.workspace}
      dir={direction}
      aria-labelledby="admin-title"
    >
      <header className={styles.header}>
        <div>
          <p className={styles.eyebrow}>{s.eyebrow}</p>
          <h1 id="admin-title">{s.pageTitle}</h1>
          <p className={styles.subtitle}>{s.pageSubtitle}</p>
        </div>
        <div className={styles.headerActions}>
          <DashboardModeToggle mode="admin" locale={locale} />
        </div>
      </header>

      <nav className={styles.tabs} aria-label={s.tabsLabel}>
        {TAB_IDS.map((tab) => (
          <Link
            key={tab}
            to={tab === "overview" ? "/admin" : `/admin?tab=${tab}`}
            aria-current={activeTab === tab ? "page" : undefined}
          >
            {s.tabs[tab]}
          </Link>
        ))}
      </nav>

      {activeTab === "overview" ? (
        <AdminOverviewSection service={service} locale={locale} s={s} />
      ) : null}
      {activeTab === "users" ? (
        <AdminUsersSection service={service} locale={locale} s={s} />
      ) : null}
      {activeTab === "classes" ? (
        <AdminClassesSection service={service} locale={locale} s={s} />
      ) : null}
      {activeTab === "requests" ? (
        <AdminRequestsSection service={service} locale={locale} s={s} />
      ) : null}
      {activeTab === "resources" ? (
        <AdminResourcesSection service={service} locale={locale} s={s} />
      ) : null}
      {activeTab === "moderation" ? (
        <AdminModerationSection service={service} locale={locale} s={s} />
      ) : null}
      {activeTab === "audit" ? (
        <AdminAuditSection service={service} locale={locale} s={s} />
      ) : null}
    </main>
  );
}
