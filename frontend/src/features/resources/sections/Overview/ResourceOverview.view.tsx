import { useCallback, useEffect, useState } from "react";
import { useLocation } from "react-router-dom";
import type { SupportedLocale } from "../../../../config/env.config";
import type {
  EnrolledCourseDto,
  OverviewScope,
} from "../../../../models/interfaces/resources.dto";
import { ResourcesApiService } from "../../../../services/ResourcesApiService";
import { useResourceQuery } from "../../useResourceQuery";
import { ClassmateHelp } from "./ClassmateHelp.view";
import { ClassUpdates } from "./ClassUpdates.view";
import { ContinueCard, type SectionStatus } from "./ContinueCard.view";
import { CourseCards } from "./CourseCards.view";
import { DueSoonCard } from "./DueSoonCard.view";
import {
  formatGreeting,
  formatRelativeMinutes,
  getOverviewCopy,
} from "./overviewI18n";
import styles from "./ResourceOverview.module.css";

type FooterTopic = "report" | "copyright" | "help";

export function ResourceOverview({
  service,
  locale = "en",
}: {
  readonly service: ResourcesApiService;
  readonly locale?: SupportedLocale;
}) {
  const { search } = useLocation();
  const copy = getOverviewCopy(locale);

  const [courseId, setCourseId] = useState("");
  const [scope, setScope] = useState<OverviewScope>("class");
  const [courseOptions, setCourseOptions] = useState<
    ReadonlyArray<EnrolledCourseDto>
  >([]);
  const [footerTopic, setFooterTopic] = useState<FooterTopic | null>(null);

  const isPreview =
    process.env.NODE_ENV === "development" &&
    new URLSearchParams(search).get("preview") === "1";

  const load = useCallback(async () => {
    if (isPreview) {
      const { getOverviewPreview } = await import("./overviewPreview");
      return getOverviewPreview({ courseId, scope });
    }
    return service.getOverview({ courseId: courseId || undefined, scope });
  }, [courseId, isPreview, scope, service]);

  const { state, reload } = useResourceQuery(load);
  const data = state.status === "ready" ? state.data : undefined;
  const sectionStatus: SectionStatus = state.status;

  // Populate course dropdown options from overview response without shrinking when filtered.
  useEffect(() => {
    if (!courseId && data?.courses?.length) {
      setCourseOptions(data.courses.map(({ id, name }) => ({ id, name })));
    }
  }, [courseId, data?.courses]);

  const availableCourseOptions: ReadonlyArray<EnrolledCourseDto> =
    courseOptions.length > 0
      ? courseOptions
      : (data?.courses?.map(({ id, name }) => ({ id, name })) ?? []);

  const updates = data?.classUpdates ?? data?.classActivity ?? [];
  const lastUpdatedIso =
    data?.lastClassUpdateAt ?? updates[0]?.occurredAt ?? null;
  const relativeUpdated = formatRelativeMinutes(lastUpdatedIso, locale);

  const showControls =
    availableCourseOptions.length > 0 ||
    courseId !== "" ||
    scope !== "class" ||
    Boolean(data?.courses);

  return (
    <div
      className={styles.overviewRoot}
      dir={locale === "ar" ? "rtl" : undefined}
    >
      <header className={styles.heading}>
        <div className={styles.greetingBlock}>
          <h1>{formatGreeting(data?.displayName, locale)}</h1>
          <p>{copy.subtitle}</p>
        </div>

        <div className={styles.headerEnd}>
          <p className={styles.privacy}>
            <svg
              aria-hidden="true"
              width="14"
              height="14"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <rect x="5" y="11" width="14" height="10" rx="2" />
              <path d="M8 11V7a4 4 0 0 1 8 0v4" />
            </svg>
            {copy.privacyNote}
          </p>

          {showControls && (
            <div className={styles.controlsBar}>
              <div className={styles.courseFilterWrap}>
                <select
                  className="themed-select"
                  aria-label={copy.courseFilterLabel}
                  value={courseId}
                  onChange={(event) => setCourseId(event.target.value)}
                >
                  <option value="">{copy.allCoursesOption}</option>
                  {availableCourseOptions.map((course) => (
                    <option key={course.id} value={course.id}>
                      {course.name}
                    </option>
                  ))}
                </select>
              </div>

              <div
                className={styles.scopeToggle}
                role="group"
                aria-label={copy.scopeGroupLabel}
              >
                <button
                  type="button"
                  aria-pressed={scope === "class"}
                  onClick={() => setScope("class")}
                >
                  {copy.scopeClass}
                </button>
                <button
                  type="button"
                  aria-pressed={scope === "mine"}
                  onClick={() => setScope("mine")}
                >
                  {copy.scopeMine}
                </button>
              </div>
            </div>
          )}
        </div>
      </header>

      <div className={styles.grid} aria-busy={sectionStatus === "loading"}>
        <ContinueCard
          status={sectionStatus}
          items={data?.continuing ?? []}
          locale={locale}
          onRetry={reload}
        />

        <DueSoonCard
          status={sectionStatus}
          items={data?.dueSoon ?? []}
          locale={locale}
          onRetry={reload}
        />

        <CourseCards
          status={sectionStatus}
          courses={data?.courses ?? []}
          locale={locale}
          selectedCourseId={courseId}
          onSelectCourse={setCourseId}
          onRetry={reload}
        />

        <ClassUpdates
          status={sectionStatus}
          items={updates}
          locale={locale}
          onRetry={reload}
        />

        <ClassmateHelp
          status={sectionStatus}
          items={data?.classmateHelp ?? []}
          pendingItems={data?.pendingClassmateHelp ?? []}
          canModerate={Boolean(data?.canModerateHelp)}
          scope={scope}
          selectedCourseId={courseId}
          locale={locale}
          service={service}
          onRefresh={reload}
          onRetry={reload}
        />
      </div>

      <footer className={styles.overviewFooter}>
        <span className={styles.lastUpdated}>
          {relativeUpdated ? copy.footerUpdatedAgo(relativeUpdated) : ""}
        </span>
        <nav className={styles.footerLinks} aria-label="Resource policies">
          <button type="button" onClick={() => setFooterTopic("report")}>
            {copy.footerReportFile}
          </button>
          <button type="button" onClick={() => setFooterTopic("copyright")}>
            {copy.footerCopyright}
          </button>
          <button type="button" onClick={() => setFooterTopic("help")}>
            {copy.footerHelp}
          </button>
        </nav>
      </footer>

      {footerTopic && (
        <div
          className={styles.infoModalBackdrop}
          role="dialog"
          aria-modal="true"
          aria-labelledby="overview-policy-title"
        >
          <div className={styles.infoModalCard}>
            <h3 id="overview-policy-title">
              {footerTopic === "report"
                ? copy.footerReportFile
                : footerTopic === "copyright"
                  ? copy.footerCopyright
                  : copy.footerHelp}
            </h3>
            <p>{copy.footerDialogBodies[footerTopic]}</p>
            <button
              type="button"
              className={styles.submitHelpBtn}
              onClick={() => setFooterTopic(null)}
            >
              {copy.footerDialogClose}
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
