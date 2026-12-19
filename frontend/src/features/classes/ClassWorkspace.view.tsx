import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useLocation, useParams } from "react-router-dom";
import { sanitizeHref } from "../../config/security.util";
import { useAppConfig } from "../../controllers/AppConfigContext";
import type { ClassDetailDto } from "../../models/interfaces/classes.dto";
import type {
  ResourceKind,
  SubmissionStatus,
} from "../../models/interfaces/resources.dto";
import { ClassesApiService } from "../../services/ClassesApiService";
import { ResourcesApiService } from "../../services/ResourcesApiService";
import { PdfViewerLink } from "../resources/PdfViewerLink";
import { isSolvable } from "../resources/resourceNavigation";
import resourceStyles from "../resources/ResourcesPage.module.css";
import { ResourceKindIcon } from "../resources/sections/Saved/ResourceKindIcon";
import { SheetsLabs } from "../resources/sections/SheetsLabs/SheetsLabs.view";
import { useResourceQuery } from "../resources/useResourceQuery";
import { ClassProjectsTab } from "./ClassProjectsTab.view";
import {
  classesIndexHref,
  classWorkspaceHref,
  getClassTab,
} from "./classesNavigation";
import { formatClassDate, getClassesStrings } from "./classes.strings";
import styles from "./ClassWorkspace.module.css";

const defaultClassesService = new ClassesApiService();
const defaultResourcesService = new ResourcesApiService();

interface Props {
  readonly classesService?: ClassesApiService;
  readonly resourcesService?: ResourcesApiService;
}

type ClassResourceCategory =
  "lectures" | "sheets" | "assignments" | "exams" | "references";

const RESOURCE_CATEGORIES: ReadonlyArray<{
  readonly id: ClassResourceCategory;
  readonly iconKind: ResourceKind;
}> = [
  { id: "lectures", iconKind: "lecture" },
  { id: "sheets", iconKind: "sheet" },
  { id: "assignments", iconKind: "lab" },
  { id: "exams", iconKind: "exam" },
  { id: "references", iconKind: "reference" },
];

export function ClassWorkspace({
  classesService = defaultClassesService,
  resourcesService = defaultResourcesService,
}: Props) {
  const { courseId = "" } = useParams();
  const { search } = useLocation();
  const { locale, direction } = useAppConfig();
  const s = getClassesStrings(locale);
  const tab = getClassTab(search);
  const preview =
    process.env.NODE_ENV === "development" &&
    new URLSearchParams(search).get("preview") === "1";

  const [detail, setDetail] = useState<ClassDetailDto | null>(null);
  const [status, setStatus] = useState<"loading" | "ready" | "error">(
    "loading",
  );
  const [pinBusy, setPinBusy] = useState(false);
  const [pinError, setPinError] = useState<string | null>(null);

  const loadDetail = useCallback(async () => {
    if (!courseId) {
      setStatus("error");
      return;
    }
    setStatus("loading");
    setPinError(null);
    try {
      if (preview) {
        const mod = await import("./classesPreview");
        const found = mod.getPreviewClassDetail(courseId);
        if (!found) {
          setDetail(null);
          setStatus("error");
          return;
        }
        setDetail(found);
      } else {
        const response = await classesService.getClassDetail(courseId);
        setDetail(response);
      }
      setStatus("ready");
    } catch {
      setDetail(null);
      setStatus("error");
    }
  }, [classesService, courseId, preview]);

  useEffect(() => {
    void loadDetail();
  }, [loadDetail]);

  async function togglePin() {
    if (!detail || pinBusy) return;
    const prevPinned = detail.course.isPinned;
    const nextPinned = !prevPinned;
    setPinBusy(true);
    setPinError(null);
    setDetail({
      ...detail,
      course: { ...detail.course, isPinned: nextPinned },
    });
    try {
      if (!preview) {
        await classesService.setPinned(detail.course.id, nextPinned);
      }
    } catch {
      setDetail((current) =>
        current
          ? {
              ...current,
              course: { ...current.course, isPinned: prevPinned },
            }
          : current,
      );
      setPinError(s.pinError);
    } finally {
      setPinBusy(false);
    }
  }

  return (
    <main className={styles.workspace} dir={direction}>
      <Link className={styles.backLink} to={classesIndexHref()}>
        <span aria-hidden="true">{direction === "rtl" ? "→" : "←"}</span>
        {s.backToClasses}
      </Link>

      {status === "loading" && (
        <div className={styles.stateCard} role="status">
          <p>{s.loadingClass}</p>
        </div>
      )}

      {status === "error" && (
        <div className={styles.stateCard} role="alert">
          <p>{s.classNotFound}</p>
          <button
            type="button"
            className={styles.clearBtn}
            onClick={() => void loadDetail()}
          >
            {s.retry}
          </button>
        </div>
      )}

      {status === "ready" && detail && (
        <>
          <header className={styles.headerPanel}>
            <div className={styles.headerTop}>
              <div className={styles.headerMeta}>
                <div className={styles.badges}>
                  {detail.course.code && (
                    <span className={styles.codeBadge}>
                      {detail.course.code}
                    </span>
                  )}
                  <span
                    className={styles.statusBadge}
                    data-status={detail.course.status}
                  >
                    {s.statuses[detail.course.status] ?? detail.course.status}
                  </span>
                </div>
                <h1>{detail.course.name}</h1>
                <p className={styles.subtitle}>
                  {[
                    detail.course.semester,
                    detail.course.academicYear,
                    detail.course.lecturerName,
                  ]
                    .filter(Boolean)
                    .join(" · ") ||
                    s.resourceCount(detail.course.resourceCount)}
                </p>
              </div>

              <button
                type="button"
                className={styles.pinButton}
                aria-pressed={detail.course.isPinned}
                disabled={pinBusy}
                onClick={() => void togglePin()}
              >
                {detail.course.isPinned ? s.unpinCourse : s.pinCourse}
              </button>
            </div>

            <nav className={styles.tabs} aria-label={detail.course.name}>
              <Link
                to={classWorkspaceHref(detail.course.id, "overview")}
                aria-current={tab === "overview" ? "page" : undefined}
              >
                {s.tabs.overview}
              </Link>
              <Link
                to={classWorkspaceHref(detail.course.id, "projects")}
                aria-current={tab === "projects" ? "page" : undefined}
              >
                {s.tabs.projects}
              </Link>
              <Link
                to={classWorkspaceHref(detail.course.id, "resources")}
                aria-current={tab === "resources" ? "page" : undefined}
              >
                {s.tabs.resources}
              </Link>
              <Link
                to={classWorkspaceHref(detail.course.id, "about")}
                aria-current={tab === "about" ? "page" : undefined}
              >
                {s.tabs.about}
              </Link>
            </nav>
          </header>

          {pinError && (
            <div className={styles.errorBanner} role="alert">
              <span>{pinError}</span>
              <button
                type="button"
                className={styles.clearBtn}
                onClick={() => setPinError(null)}
              >
                ×
              </button>
            </div>
          )}

          {tab === "overview" && <ClassOverviewTab detail={detail} />}
          {tab === "projects" && (
            <ClassProjectsTab key={detail.course.id} course={detail.course} />
          )}
          {tab === "resources" && (
            <ClassResourcesTab
              key={detail.course.id}
              courseId={detail.course.id}
              service={resourcesService}
            />
          )}
          {tab === "about" && <ClassAboutTab detail={detail} />}
        </>
      )}
    </main>
  );
}

function ClassOverviewTab({ detail }: { readonly detail: ClassDetailDto }) {
  const { locale } = useAppConfig();
  const s = getClassesStrings(locale);
  const { course, admins, announcements, recentActivity, upcomingEvents } =
    detail;

  return (
    <div className={styles.overviewGrid}>
      <section className={styles.card} aria-labelledby="overview-desc-heading">
        <h2 id="overview-desc-heading">{s.overview.descriptionHeading}</h2>
        {course.description ? (
          <p className={styles.bodyText}>{course.description}</p>
        ) : (
          <p className={styles.muted}>{s.overview.noDescription}</p>
        )}
      </section>

      <section className={styles.card} aria-labelledby="overview-staff-heading">
        <h2 id="overview-staff-heading">{s.overview.staffHeading}</h2>
        <dl className={styles.infoList}>
          <div>
            <dt>{s.lecturerLabel}</dt>
            <dd>{course.lecturerName || s.notAssigned}</dd>
          </div>
          <div>
            <dt>{s.tasLabel}</dt>
            <dd>
              {course.teachingAssistants.length > 0
                ? course.teachingAssistants.join(", ")
                : s.notAssigned}
            </dd>
          </div>
          <div>
            <dt>{s.overview.adminsLabel}</dt>
            <dd>
              {admins.length > 0 ? (
                <ul className={styles.adminChips}>
                  {admins.map((admin) => (
                    <li key={admin.userId}>
                      <span>{admin.username}</span>
                      <span className={styles.adminRole}>
                        {admin.roleLabel}
                      </span>
                    </li>
                  ))}
                </ul>
              ) : (
                s.overview.noAdmins
              )}
            </dd>
          </div>
        </dl>
      </section>

      <section
        className={`${styles.card} ${styles.fullSpan}`}
        aria-labelledby="overview-announcements-heading"
      >
        <h2 id="overview-announcements-heading">
          {s.overview.announcementsHeading}
        </h2>
        {announcements.length > 0 ? (
          <ul className={styles.list}>
            {announcements.map((item) => (
              <li
                key={item.id}
                className={styles.announcement}
                data-important={item.isImportant}
              >
                <div className={styles.announcementHead}>
                  <strong>{item.title}</strong>
                  {item.isImportant && (
                    <span className={styles.importantPill}>
                      {s.importantNotice}
                    </span>
                  )}
                </div>
                <p>{item.body}</p>
                <small>
                  {[
                    item.authorName
                      ? s.overview.postedBy(item.authorName)
                      : null,
                    formatClassDate(item.createdAt, locale, true),
                  ]
                    .filter(Boolean)
                    .join(" · ")}
                </small>
              </li>
            ))}
          </ul>
        ) : (
          <p className={styles.muted}>{s.overview.noAnnouncements}</p>
        )}
      </section>

      <section
        className={styles.card}
        aria-labelledby="overview-activity-heading"
      >
        <h2 id="overview-activity-heading">{s.overview.activityHeading}</h2>
        {recentActivity.length > 0 ? (
          <ul className={styles.list}>
            {recentActivity.map((item) => {
              const safeUrl = sanitizeHref(item.resourceUrl ?? "");
              return (
                <li key={item.id} className={styles.itemRow}>
                  <div className={styles.itemInfo}>
                    <strong>{item.title}</strong>
                    <div className={styles.itemMeta}>
                      <span className={styles.kindBadge}>
                        {item.kind.replace("-", " ")}
                      </span>
                      <span>
                        {item.change === "new"
                          ? s.overview.activityNew
                          : s.overview.activityUpdated}
                      </span>
                      <time dateTime={item.occurredAt}>
                        {formatClassDate(item.occurredAt, locale)}
                      </time>
                    </div>
                  </div>
                  {safeUrl !== "#" && (
                    <PdfViewerLink
                      className={styles.itemAction}
                      href={safeUrl}
                      documentTitle={item.title}
                      resourceId={item.resourceId}
                      solve={isSolvable(item.kind as ResourceKind)}
                    >
                      {s.overview.openResource}
                    </PdfViewerLink>
                  )}
                </li>
              );
            })}
          </ul>
        ) : (
          <p className={styles.muted}>{s.overview.noActivity}</p>
        )}
      </section>

      <section
        className={styles.card}
        aria-labelledby="overview-events-heading"
      >
        <h2 id="overview-events-heading">{s.overview.eventsHeading}</h2>
        {upcomingEvents.length > 0 ? (
          <ul className={styles.list}>
            {upcomingEvents.map((event) => {
              const safeUrl = sanitizeHref(event.resourceUrl ?? "");
              const submitted = event.submissionStatus === "submitted";
              return (
                <li key={event.id} className={styles.itemRow}>
                  <div className={styles.itemInfo}>
                    <strong>{event.title}</strong>
                    <div className={styles.itemMeta}>
                      <span className={styles.kindBadge}>{event.kind}</span>
                      <span
                        className={styles.statusPill}
                        data-submitted={submitted}
                      >
                        {submitted
                          ? s.overview.submitted
                          : s.overview.unsubmitted}
                      </span>
                      <time dateTime={event.dueAt}>
                        {formatClassDate(event.dueAt, locale, true)}
                      </time>
                    </div>
                  </div>
                  {safeUrl !== "#" && (
                    <PdfViewerLink
                      className={styles.itemAction}
                      href={safeUrl}
                      documentTitle={event.title}
                      resourceId={event.id}
                      solve
                    >
                      {s.overview.openResource}
                    </PdfViewerLink>
                  )}
                </li>
              );
            })}
          </ul>
        ) : (
          <p className={styles.muted}>{s.overview.noEvents}</p>
        )}
      </section>
    </div>
  );
}

function ClassResourcesTab({
  courseId,
  service,
}: {
  readonly courseId: string;
  readonly service: ResourcesApiService;
}) {
  const { locale } = useAppConfig();
  const s = getClassesStrings(locale);

  const [category, setCategory] = useState<ClassResourceCategory>("lectures");
  const [submissionStatus, setSubmissionStatus] = useState<
    SubmissionStatus | ""
  >("");

  function selectCategory(next: ClassResourceCategory) {
    setCategory(next);
    setSubmissionStatus("");
  }

  function clearFilters() {
    setSubmissionStatus("");
  }

  const isTrackable = category === "sheets" || category === "assignments";
  const hasSubmissionFilter = Boolean(isTrackable && submissionStatus);
  const sheetFilters = useMemo(
    () => ({
      query: "",
      kind: (category === "sheets" ? "sheet" : "") as ResourceKind | "",
      courseId,
      ...(submissionStatus ? { submissionStatus } : {}),
    }),
    [category, courseId, submissionStatus],
  );

  return (
    <div className={styles.resourcesShell}>
      <div className={styles.resourcesBar}>
        <div
          className={styles.subTabs}
          role="group"
          aria-label={s.resources.menuLabel}
        >
          {RESOURCE_CATEGORIES.map(({ id, iconKind }) => (
            <button
              key={id}
              type="button"
              className={styles.categoryBtn}
              aria-pressed={category === id}
              onClick={() => selectCategory(id)}
            >
              <span className={styles.categoryIcon} aria-hidden="true">
                <ResourceKindIcon kind={iconKind} />
              </span>
              <span>{s.resources[id]}</span>
            </button>
          ))}
        </div>

        {isTrackable && (
          <div className={styles.resourceFilters}>
            <label>
              <span>{s.resources.submissionStatus}</span>
              <select
                className="themed-select"
                value={submissionStatus}
                onChange={(event) =>
                  setSubmissionStatus(
                    event.target.value as SubmissionStatus | "",
                  )
                }
              >
                <option value="">{s.resources.anyStatus}</option>
                <option value="submitted">{s.resources.submitted}</option>
                <option value="unsubmitted">{s.resources.unsubmitted}</option>
              </select>
            </label>

            {hasSubmissionFilter && (
              <button
                type="button"
                className={styles.clearBtn}
                onClick={clearFilters}
              >
                {s.resources.clear}
              </button>
            )}
          </div>
        )}
      </div>

      {isTrackable ? (
        <SheetsLabs
          key={`${category}-${courseId}-${submissionStatus}`}
          filters={sheetFilters}
          service={service}
          onClear={clearFilters}
          showClear={hasSubmissionFilter}
          heading={
            category === "sheets" ? s.resources.sheets : s.resources.assignments
          }
          emptyMessage={
            hasSubmissionFilter
              ? undefined
              : category === "sheets"
                ? s.resources.empty.sheets
                : s.resources.empty.assignments
          }
          errorMessage={s.resources.loadError}
          loadingMessage={s.resources.loading}
          listAriaLabel={
            category === "sheets" ? s.resources.sheets : s.resources.assignments
          }
        />
      ) : (
        <ClassResourceList
          key={`${category}-${courseId}`}
          category={category}
          courseId={courseId}
          heading={s.resources[category]}
          emptyMessage={s.resources.empty[category]}
          service={service}
        />
      )}
    </div>
  );
}

function ClassResourceList({
  category,
  courseId,
  heading,
  emptyMessage,
  service,
}: {
  readonly category: "lectures" | "exams" | "references";
  readonly courseId: string;
  readonly heading: string;
  readonly emptyMessage: string;
  readonly service: ResourcesApiService;
}) {
  const { locale } = useAppConfig();
  const s = getClassesStrings(locale);

  const load = useCallback(async () => {
    if (category === "lectures") {
      return service.getLectures(courseId);
    }
    const items = await service.getMaterials(courseId);
    if (category === "exams") {
      return items.filter(
        (item) => item.kind === "exam" || item.kind === "past-paper",
      );
    }
    return items.filter((item) => item.kind === "reference");
  }, [category, courseId, service]);

  const { state } = useResourceQuery(load);

  return (
    <section
      className={resourceStyles.panel}
      aria-labelledby="class-resources-heading"
    >
      <div className={resourceStyles.panelHeading}>
        <h1 id="class-resources-heading" className={resourceStyles.panelTitle}>
          {heading}
        </h1>
      </div>

      {state.status === "loading" && <p role="status">{s.resources.loading}</p>}
      {state.status === "error" && <p role="status">{s.resources.loadError}</p>}
      {state.status === "ready" &&
        (state.data.length ? (
          <ul className={resourceStyles.searchResults}>
            {state.data.map((item) => {
              const href = sanitizeHref(item.resourceUrl ?? "");
              const kindLabel = s.resources.kinds[item.kind] ?? item.kind;
              return (
                <li key={item.id}>
                  {href !== "#" ? (
                    <PdfViewerLink
                      href={href}
                      documentTitle={item.title}
                      resourceId={item.id}
                      solve={isSolvable(item.kind)}
                    >
                      <strong>{item.title}</strong>
                      <small>
                        {item.courseName} · {kindLabel}
                      </small>
                    </PdfViewerLink>
                  ) : (
                    <p>
                      {item.title} · {item.courseName} · {kindLabel}
                    </p>
                  )}
                </li>
              );
            })}
          </ul>
        ) : (
          <p role="status">{emptyMessage}</p>
        ))}
    </section>
  );
}

function ClassAboutTab({ detail }: { readonly detail: ClassDetailDto }) {
  const { locale } = useAppConfig();
  const s = getClassesStrings(locale);
  const { course, admins } = detail;

  return (
    <div className={styles.aboutGrid}>
      <section
        className={`${styles.card} ${styles.fullSpan}`}
        aria-labelledby="about-desc-heading"
      >
        <h2 id="about-desc-heading">{s.about.descriptionHeading}</h2>
        {course.description ? (
          <p className={styles.bodyText}>{course.description}</p>
        ) : (
          <p className={styles.muted}>{s.overview.noDescription}</p>
        )}
      </section>

      <section className={styles.card} aria-labelledby="about-academic-heading">
        <h2 id="about-academic-heading">{s.about.academicHeading}</h2>
        <dl className={styles.academicFacts}>
          <div>
            <dt>{s.about.codeLabel}</dt>
            <dd>{course.code || s.about.notSpecified}</dd>
          </div>
          <div>
            <dt>{s.about.semesterLabel}</dt>
            <dd>{course.semester || s.about.notSpecified}</dd>
          </div>
          <div>
            <dt>{s.about.academicYearLabel}</dt>
            <dd>{course.academicYear || s.about.notSpecified}</dd>
          </div>
          <div>
            <dt>{s.about.levelLabel}</dt>
            <dd>
              {course.academicLevel != null
                ? s.about.levelValue(course.academicLevel)
                : s.about.notSpecified}
            </dd>
          </div>
          <div>
            <dt>{s.about.bylawsYearLabel}</dt>
            <dd>{course.bylawsYear ?? s.about.notSpecified}</dd>
          </div>
          <div>
            <dt>{s.about.groupLabel}</dt>
            <dd>
              {course.groupNumber != null
                ? s.about.groupValue(course.groupNumber)
                : s.about.notSpecified}
            </dd>
          </div>
          <div>
            <dt>{s.about.statusLabel}</dt>
            <dd>{s.statuses[course.status] ?? course.status}</dd>
          </div>
          <div>
            <dt>{s.about.resourcesLabel}</dt>
            <dd>{s.resourceCount(course.resourceCount)}</dd>
          </div>
        </dl>
      </section>

      <section className={styles.card} aria-labelledby="about-staff-heading">
        <h2 id="about-staff-heading">{s.about.staffHeading}</h2>
        <dl className={styles.infoList}>
          <div>
            <dt>{s.lecturerLabel}</dt>
            <dd>{course.lecturerName || s.notAssigned}</dd>
          </div>
          <div>
            <dt>{s.tasLabel}</dt>
            <dd>
              {course.teachingAssistants.length > 0
                ? course.teachingAssistants.join(", ")
                : s.notAssigned}
            </dd>
          </div>
          <div>
            <dt>{s.overview.adminsLabel}</dt>
            <dd>
              {admins.length > 0 ? (
                <ul className={styles.adminChips}>
                  {admins.map((admin) => (
                    <li key={admin.userId}>
                      <span>{admin.username}</span>
                      <span className={styles.adminRole}>
                        {admin.roleLabel}
                      </span>
                    </li>
                  ))}
                </ul>
              ) : (
                s.overview.noAdmins
              )}
            </dd>
          </div>
        </dl>
      </section>
    </div>
  );
}
