import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { useAppConfig } from "../../controllers/AppConfigContext";
import type {
  ClassCardDto,
  CourseCatalogItemDto,
  CourseStatus,
  PendingEnrollmentRequestDto,
} from "../../models/interfaces/classes.dto";
import { ClassesApiService } from "../../services/ClassesApiService";
import {
  availableSemesters,
  filterAndSortClasses,
  type ClassSortKey,
} from "./classesFilterSort";
import { classWorkspaceHref } from "./classesNavigation";
import { formatClassDate, getClassesStrings } from "./classes.strings";
import styles from "./ClassesPage.module.css";

const defaultService = new ClassesApiService();

interface Props {
  readonly service?: ClassesApiService;
}

function PinIcon({ filled }: { readonly filled: boolean }) {
  return (
    <svg
      aria-hidden="true"
      width="18"
      height="18"
      viewBox="0 0 24 24"
      fill={filled ? "currentColor" : "none"}
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2" />
    </svg>
  );
}

export function ClassesPage({ service = defaultService }: Props) {
  const { locale, direction } = useAppConfig();
  const s = getClassesStrings(locale);
  const { search } = useLocation();
  const preview =
    process.env.NODE_ENV === "development" &&
    new URLSearchParams(search).get("preview") === "1";

  const [courses, setCourses] = useState<ReadonlyArray<ClassCardDto>>([]);
  const [status, setStatus] = useState<"loading" | "ready" | "error">(
    "loading",
  );
  const [pinError, setPinError] = useState<string | null>(null);
  const [pendingPinIds, setPendingPinIds] = useState<ReadonlySet<string>>(
    () => new Set(),
  );

  const [catalog, setCatalog] = useState<ReadonlyArray<CourseCatalogItemDto>>(
    [],
  );
  const [catalogStatus, setCatalogStatus] = useState<
    "idle" | "loading" | "ready" | "error"
  >("idle");
  const [enrollOpen, setEnrollOpen] = useState(false);
  const [enrollQuery, setEnrollQuery] = useState("");
  const [enrollActionId, setEnrollActionId] = useState<string | null>(null);
  const [enrollError, setEnrollError] = useState<string | null>(null);

  const [canManageApprovals, setCanManageApprovals] = useState(false);
  const [pendingApprovals, setPendingApprovals] = useState<
    ReadonlyArray<PendingEnrollmentRequestDto>
  >([]);
  const [reviewingId, setReviewingId] = useState<string | null>(null);
  const [reviewError, setReviewError] = useState<string | null>(null);

  const [query, setQuery] = useState("");
  const [statusFilter, setStatusFilter] = useState<CourseStatus | "">("");
  const [semesterFilter, setSemesterFilter] = useState("");
  const [pinnedOnly, setPinnedOnly] = useState(false);
  const [sort, setSort] = useState<ClassSortKey>("pinned");

  const loadAuxData = useCallback(async () => {
    if (preview) {
      const mod = await import("./classesPreview");
      setCatalog((prev) => (prev.length > 0 ? prev : mod.previewCatalog));
      setCatalogStatus("ready");
      return;
    }
    try {
      const [catRes, pendingRes] = await Promise.allSettled([
        service.listCatalog(),
        service.listPendingEnrollmentRequests(),
      ]);
      if (
        catRes.status === "fulfilled" &&
        catRes.value &&
        Array.isArray(catRes.value.items)
      ) {
        setCatalog(catRes.value.items);
        setCatalogStatus("ready");
      }
      if (
        pendingRes.status === "fulfilled" &&
        pendingRes.value &&
        pendingRes.value.canManage === true &&
        Array.isArray(pendingRes.value.items)
      ) {
        setCanManageApprovals(true);
        setPendingApprovals(pendingRes.value.items);
      }
    } catch {
      // Optional background hydration should not fail the primary classes view.
    }
  }, [preview, service]);

  const loadClasses = useCallback(async () => {
    setStatus((prev) => (prev === "ready" ? "ready" : "loading"));
    setPinError(null);
    try {
      if (preview) {
        const mod = await import("./classesPreview");
        setCourses(mod.previewClasses);
      } else {
        const response = await service.listClasses();
        setCourses(response.items);
      }
      setStatus("ready");
      void loadAuxData();
    } catch {
      setStatus("error");
    }
  }, [loadAuxData, preview, service]);

  useEffect(() => {
    void loadClasses();
  }, [loadClasses]);

  const loadCatalogForDialog = useCallback(async () => {
    setCatalogStatus("loading");
    setEnrollError(null);
    try {
      if (preview) {
        const mod = await import("./classesPreview");
        setCatalog((prev) => (prev.length > 0 ? prev : mod.previewCatalog));
      } else {
        const response = await service.listCatalog();
        setCatalog(response.items);
      }
      setCatalogStatus("ready");
    } catch {
      setCatalogStatus("error");
    }
  }, [preview, service]);

  function openEnrollModal() {
    setEnrollOpen(true);
    setEnrollError(null);
    void loadCatalogForDialog();
  }

  function closeEnrollModal() {
    setEnrollOpen(false);
    setEnrollQuery("");
    setEnrollError(null);
  }

  useEffect(() => {
    if (!enrollOpen) return;
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") {
        closeEnrollModal();
      }
    }
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [enrollOpen]);

  async function requestToJoin(course: CourseCatalogItemDto) {
    if (enrollActionId) return;
    setEnrollActionId(course.id);
    setEnrollError(null);
    try {
      if (preview) {
        const fakeId = `preview-req-${course.id}`;
        setCatalog((prev) =>
          prev.map((item) =>
            item.id === course.id
              ? {
                  ...item,
                  enrollmentStatus: "pending",
                  requestId: fakeId,
                  requestedAt: new Date().toISOString(),
                  rejectionReason: null,
                }
              : item,
          ),
        );
      } else {
        const created = await service.requestEnrollment(course.id);
        setCatalog((prev) =>
          prev.map((item) =>
            item.id === course.id
              ? {
                  ...item,
                  enrollmentStatus: "pending",
                  requestId: created.id,
                  requestedAt: created.createdAt,
                  rejectionReason: null,
                }
              : item,
          ),
        );
      }
    } catch {
      setEnrollError(s.enroll.requestError);
    } finally {
      setEnrollActionId(null);
    }
  }

  async function cancelJoinRequest(course: CourseCatalogItemDto) {
    if (!course.requestId || enrollActionId) return;
    setEnrollActionId(course.id);
    setEnrollError(null);
    try {
      if (!preview) {
        await service.cancelEnrollmentRequest(course.requestId);
      }
      setCatalog((prev) =>
        prev.map((item) =>
          item.id === course.id
            ? {
                ...item,
                enrollmentStatus: "none",
                requestId: null,
                requestedAt: null,
              }
            : item,
        ),
      );
    } catch {
      setEnrollError(s.enroll.requestError);
    } finally {
      setEnrollActionId(null);
    }
  }

  async function handleReviewRequest(
    request: PendingEnrollmentRequestDto,
    decision: "approved" | "rejected",
  ) {
    if (reviewingId) return;
    setReviewingId(request.id);
    setReviewError(null);
    try {
      await service.reviewEnrollmentRequest(request.id, decision);
      setPendingApprovals((prev) =>
        prev.filter((item) => item.id !== request.id),
      );
      if (decision === "approved") {
        void loadClasses();
      }
    } catch {
      setReviewError(s.enroll.reviewError);
    } finally {
      setReviewingId(null);
    }
  }

  async function togglePin(course: ClassCardDto) {
    if (pendingPinIds.has(course.id)) return;
    const nextPinned = !course.isPinned;
    setPinError(null);
    setPendingPinIds((prev) => new Set(prev).add(course.id));
    setCourses((prev) =>
      prev.map((item) =>
        item.id === course.id ? { ...item, isPinned: nextPinned } : item,
      ),
    );

    try {
      if (!preview) {
        await service.setPinned(course.id, nextPinned);
      }
    } catch {
      setCourses((prev) =>
        prev.map((item) =>
          item.id === course.id ? { ...item, isPinned: course.isPinned } : item,
        ),
      );
      setPinError(s.pinError);
    } finally {
      setPendingPinIds((prev) => {
        const next = new Set(prev);
        next.delete(course.id);
        return next;
      });
    }
  }

  const semesters = useMemo(() => availableSemesters(courses), [courses]);
  const visibleCourses = useMemo(
    () =>
      filterAndSortClasses(courses, {
        query,
        status: statusFilter,
        semester: semesterFilter,
        pinnedOnly,
        sort,
      }),
    [courses, query, statusFilter, semesterFilter, pinnedOnly, sort],
  );

  const hasActiveFilters = Boolean(
    query.trim() || statusFilter || semesterFilter || pinnedOnly,
  );

  const pendingStudentRequests = useMemo(
    () => catalog.filter((item) => item && item.enrollmentStatus === "pending"),
    [catalog],
  );

  const filteredCatalog = useMemo(() => {
    const needle = enrollQuery.trim().toLocaleLowerCase();
    if (!needle) return catalog;
    return catalog.filter((item) =>
      [item.name, item.code ?? "", item.lecturerName ?? ""].some((value) =>
        value.toLocaleLowerCase().includes(needle),
      ),
    );
  }, [catalog, enrollQuery]);

  function clearAllFilters() {
    setQuery("");
    setStatusFilter("");
    setSemesterFilter("");
    setPinnedOnly(false);
  }

  return (
    <main
      className={styles.workspace}
      dir={direction}
      aria-labelledby="classes-page-title"
    >
      <header className={styles.header}>
        <div>
          <h1 id="classes-page-title">{s.pageTitle}</h1>
          <p className={styles.subtitle}>{s.pageSubtitle}</p>
        </div>
        <button
          type="button"
          className={styles.enrollBtn}
          onClick={openEnrollModal}
        >
          {s.enroll.openButton}
        </button>
      </header>

      <section className={styles.controls} aria-label={s.searchLabel}>
        <label className={styles.controlField}>
          <span>{s.searchLabel}</span>
          <input
            type="search"
            value={query}
            placeholder={s.searchPlaceholder}
            onChange={(event) => setQuery(event.target.value)}
          />
        </label>

        <label className={styles.controlField}>
          <span>{s.statusFilterLabel}</span>
          <select
            className="themed-select"
            value={statusFilter}
            onChange={(event) =>
              setStatusFilter(event.target.value as CourseStatus | "")
            }
          >
            <option value="">{s.allStatuses}</option>
            {(["active", "upcoming", "completed", "archived"] as const).map(
              (value) => (
                <option key={value} value={value}>
                  {s.statuses[value]}
                </option>
              ),
            )}
          </select>
        </label>

        <label className={styles.controlField}>
          <span>{s.semesterFilterLabel}</span>
          <select
            className="themed-select"
            value={semesterFilter}
            onChange={(event) => setSemesterFilter(event.target.value)}
            disabled={semesters.length === 0}
          >
            <option value="">{s.allSemesters}</option>
            {semesters.map((sem) => (
              <option key={sem} value={sem}>
                {sem}
              </option>
            ))}
          </select>
        </label>

        <label className={styles.controlField}>
          <span>{s.sortLabel}</span>
          <select
            className="themed-select"
            value={sort}
            onChange={(event) => setSort(event.target.value as ClassSortKey)}
          >
            <option value="pinned">{s.sortOptions.pinned}</option>
            <option value="name-asc">{s.sortOptions.nameAsc}</option>
            <option value="name-desc">{s.sortOptions.nameDesc}</option>
            <option value="code">{s.sortOptions.code}</option>
            <option value="recent">{s.sortOptions.recent}</option>
          </select>
        </label>

        <div className={styles.controlActions}>
          <button
            type="button"
            className={styles.pinFilterBtn}
            aria-pressed={pinnedOnly}
            onClick={() => setPinnedOnly((prev) => !prev)}
          >
            {s.pinnedOnly}
          </button>
          {hasActiveFilters && (
            <button
              type="button"
              className={styles.clearBtn}
              onClick={clearAllFilters}
            >
              {s.clearFilters}
            </button>
          )}
        </div>
      </section>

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

      {pendingStudentRequests.length > 0 && (
        <section
          className={styles.pendingSection}
          aria-labelledby="pending-requests-heading"
        >
          <h2 id="pending-requests-heading">{s.enroll.pendingSectionTitle}</h2>
          <ul className={styles.pendingList}>
            {pendingStudentRequests.map((item) => (
              <li key={item.id} className={styles.pendingRow}>
                <div className={styles.pendingMeta}>
                  {item.code && (
                    <span className={styles.codeBadge}>{item.code}</span>
                  )}
                  <strong>{item.name}</strong>
                  <span className={styles.pendingBadge}>
                    {s.enroll.pendingBadge}
                  </span>
                </div>
                {item.requestId && (
                  <button
                    type="button"
                    className={styles.clearBtn}
                    disabled={enrollActionId === item.id}
                    onClick={() => void cancelJoinRequest(item)}
                  >
                    {enrollActionId === item.id
                      ? s.enroll.cancelling
                      : s.enroll.cancelRequest}
                  </button>
                )}
              </li>
            ))}
          </ul>
        </section>
      )}

      {canManageApprovals && pendingApprovals.length > 0 && (
        <section
          className={styles.adminSection}
          aria-labelledby="admin-approvals-heading"
        >
          <div className={styles.adminSectionHead}>
            <div>
              <h2 id="admin-approvals-heading">{s.enroll.adminSectionTitle}</h2>
              <p className={styles.adminSubtitle}>
                {s.enroll.adminSectionSubtitle}
              </p>
            </div>
          </div>

          {reviewError && (
            <div className={styles.errorBanner} role="alert">
              <span>{reviewError}</span>
              <button
                type="button"
                className={styles.clearBtn}
                onClick={() => setReviewError(null)}
              >
                ×
              </button>
            </div>
          )}

          <ul className={styles.pendingList}>
            {pendingApprovals.map((req) => (
              <li key={req.id} className={styles.pendingRow}>
                <div className={styles.pendingMeta}>
                  {req.courseCode && (
                    <span className={styles.codeBadge}>{req.courseCode}</span>
                  )}
                  <strong>{req.courseName}</strong>
                  <span className={styles.requestAuthor}>
                    {s.enroll.requestedBy(req.username)}
                  </span>
                </div>
                <div className={styles.reviewActions}>
                  <button
                    type="button"
                    className={styles.approveBtn}
                    disabled={reviewingId === req.id}
                    onClick={() => void handleReviewRequest(req, "approved")}
                  >
                    {reviewingId === req.id
                      ? s.enroll.approving
                      : s.enroll.approve}
                  </button>
                  <button
                    type="button"
                    className={styles.rejectBtn}
                    disabled={reviewingId === req.id}
                    onClick={() => void handleReviewRequest(req, "rejected")}
                  >
                    {reviewingId === req.id
                      ? s.enroll.rejecting
                      : s.enroll.reject}
                  </button>
                </div>
              </li>
            ))}
          </ul>
        </section>
      )}

      {status === "loading" && (
        <div className={styles.stateCard} role="status">
          <p>{s.loadingClasses}</p>
        </div>
      )}

      {status === "error" && (
        <div className={styles.stateCard} role="alert">
          <p>{s.loadError}</p>
          <button
            type="button"
            className={styles.retryBtn}
            onClick={() => void loadClasses()}
          >
            {s.retry}
          </button>
        </div>
      )}

      {status === "ready" && courses.length === 0 && (
        <div className={styles.stateCard} role="status">
          <p>{s.emptyEnrolled}</p>
          <button
            type="button"
            className={styles.enrollBtn}
            onClick={openEnrollModal}
          >
            {s.enroll.openButton}
          </button>
        </div>
      )}

      {status === "ready" &&
        courses.length > 0 &&
        visibleCourses.length === 0 && (
          <div className={styles.stateCard} role="status">
            <p>{s.emptyFiltered}</p>
            <button
              type="button"
              className={styles.clearBtn}
              onClick={clearAllFilters}
            >
              {s.clearFilters}
            </button>
          </div>
        )}

      {status === "ready" && visibleCourses.length > 0 && (
        <div className={styles.grid}>
          {visibleCourses.map((course) => {
            const termParts = [course.semester, course.academicYear].filter(
              Boolean,
            );
            return (
              <article
                key={course.id}
                className={styles.card}
                data-status={course.status}
                data-pinned={course.isPinned}
                aria-label={course.name}
              >
                <div className={styles.cardTop}>
                  <div className={styles.badges}>
                    {course.code && (
                      <span className={styles.codeBadge}>{course.code}</span>
                    )}
                    <span
                      className={styles.statusBadge}
                      data-status={course.status}
                    >
                      {s.statuses[course.status] ?? course.status}
                    </span>
                  </div>
                  <button
                    type="button"
                    className={styles.pinBtn}
                    aria-pressed={course.isPinned}
                    aria-label={
                      course.isPinned
                        ? `${s.unpinCourse}: ${course.name}`
                        : `${s.pinCourse}: ${course.name}`
                    }
                    title={course.isPinned ? s.unpinCourse : s.pinCourse}
                    disabled={pendingPinIds.has(course.id)}
                    onClick={() => void togglePin(course)}
                  >
                    <PinIcon filled={course.isPinned} />
                  </button>
                </div>

                <div>
                  <h2 className={styles.cardTitle}>
                    <Link to={classWorkspaceHref(course.id)}>
                      {course.name}
                    </Link>
                  </h2>
                  {termParts.length > 0 && (
                    <p className={styles.termLine}>{termParts.join(" · ")}</p>
                  )}
                </div>

                <dl className={styles.staffList}>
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
                </dl>

                {course.latestUpdate && (
                  <div
                    className={styles.updateBox}
                    data-important={course.latestUpdate.isImportant}
                  >
                    <div className={styles.updateHeader}>
                      <span>
                        {course.latestUpdate.isImportant
                          ? s.importantNotice
                          : s.recentUpdateLabel}
                      </span>
                      <time dateTime={course.latestUpdate.occurredAt}>
                        {formatClassDate(
                          course.latestUpdate.occurredAt,
                          locale,
                        )}
                      </time>
                    </div>
                    <strong>{course.latestUpdate.title}</strong>
                  </div>
                )}

                {course.nextDeadline && (
                  <p className={styles.deadlineLine}>
                    <strong>{s.upcomingDeadlineLabel}:</strong>{" "}
                    {course.nextDeadline.title} ·{" "}
                    <time dateTime={course.nextDeadline.dueAt}>
                      {formatClassDate(course.nextDeadline.dueAt, locale, true)}
                    </time>
                  </p>
                )}

                <div className={styles.cardFooter}>
                  <span className={styles.resourceCount}>
                    {s.resourceCount(course.resourceCount)}
                  </span>
                  <Link
                    className={styles.openLink}
                    to={classWorkspaceHref(course.id)}
                  >
                    {s.openClass}
                    <span aria-hidden="true">
                      {direction === "rtl" ? "←" : "→"}
                    </span>
                  </Link>
                </div>
              </article>
            );
          })}
        </div>
      )}
      {enrollOpen && (
        <div
          className={styles.modalBackdrop}
          role="presentation"
          onClick={(event) => {
            if (event.target === event.currentTarget) {
              closeEnrollModal();
            }
          }}
        >
          <div
            className={styles.modalDialog}
            role="dialog"
            aria-modal="true"
            aria-labelledby="enroll-dialog-title"
            dir={direction}
          >
            <div className={styles.modalHeader}>
              <div>
                <h2 id="enroll-dialog-title">{s.enroll.dialogTitle}</h2>
                <p className={styles.modalSubtitle}>
                  {s.enroll.dialogSubtitle}
                </p>
              </div>
              <button
                type="button"
                className={styles.clearBtn}
                onClick={closeEnrollModal}
              >
                {s.enroll.close}
              </button>
            </div>

            <label className={styles.modalSearch}>
              <span>{s.enroll.searchLabel}</span>
              <input
                type="search"
                value={enrollQuery}
                placeholder={s.enroll.searchPlaceholder}
                onChange={(event) => setEnrollQuery(event.target.value)}
              />
            </label>

            {enrollError && (
              <div className={styles.errorBanner} role="alert">
                <span>{enrollError}</span>
                <button
                  type="button"
                  className={styles.clearBtn}
                  onClick={() => setEnrollError(null)}
                >
                  ×
                </button>
              </div>
            )}

            {catalogStatus === "loading" && (
              <p className={styles.modalMessage} role="status">
                {s.enroll.loadingCatalog}
              </p>
            )}

            {catalogStatus === "error" && (
              <div className={styles.modalMessage} role="alert">
                <p>{s.enroll.catalogError}</p>
                <button
                  type="button"
                  className={styles.retryBtn}
                  onClick={() => void loadCatalogForDialog()}
                >
                  {s.retry}
                </button>
              </div>
            )}

            {catalogStatus === "ready" && catalog.length === 0 && (
              <p className={styles.modalMessage} role="status">
                {s.enroll.emptyCatalog}
              </p>
            )}

            {catalogStatus === "ready" &&
              catalog.length > 0 &&
              filteredCatalog.length === 0 && (
                <p className={styles.modalMessage} role="status">
                  {s.enroll.emptyCatalogFiltered}
                </p>
              )}

            {catalogStatus === "ready" && filteredCatalog.length > 0 && (
              <ul className={`${styles.catalogList} themed-scrollbar`}>
                {filteredCatalog.map((item) => {
                  const busy = enrollActionId === item.id;
                  const termInfo = [
                    item.semester,
                    item.academicYear,
                    item.lecturerName,
                  ]
                    .filter(Boolean)
                    .join(" · ");
                  return (
                    <li key={item.id} className={styles.catalogRow}>
                      <div className={styles.catalogInfo}>
                        <div className={styles.badges}>
                          {item.code && (
                            <span className={styles.codeBadge}>
                              {item.code}
                            </span>
                          )}
                          <span
                            className={styles.statusBadge}
                            data-status={item.status}
                          >
                            {s.statuses[item.status] ?? item.status}
                          </span>
                        </div>
                        <strong>{item.name}</strong>
                        {termInfo && (
                          <small className={styles.catalogMeta}>
                            {termInfo}
                          </small>
                        )}
                        {item.enrollmentStatus === "rejected" &&
                          item.rejectionReason && (
                            <small className={styles.rejectionReason}>
                              {item.rejectionReason}
                            </small>
                          )}
                      </div>

                      <div className={styles.catalogAction}>
                        {item.enrollmentStatus === "enrolled" && (
                          <span className={styles.enrolledBadge}>
                            {s.enroll.enrolledBadge}
                          </span>
                        )}
                        {item.enrollmentStatus === "pending" && (
                          <div className={styles.pendingActions}>
                            <span className={styles.pendingBadge}>
                              {s.enroll.pendingBadge}
                            </span>
                            {item.requestId && (
                              <button
                                type="button"
                                className={styles.clearBtn}
                                disabled={busy}
                                onClick={() => void cancelJoinRequest(item)}
                              >
                                {busy
                                  ? s.enroll.cancelling
                                  : s.enroll.cancelRequest}
                              </button>
                            )}
                          </div>
                        )}
                        {(item.enrollmentStatus === "none" ||
                          item.enrollmentStatus === "rejected") && (
                          <div className={styles.pendingActions}>
                            {item.enrollmentStatus === "rejected" && (
                              <span className={styles.rejectedBadge}>
                                {s.enroll.rejectedBadge}
                              </span>
                            )}
                            <button
                              type="button"
                              className={styles.requestJoinBtn}
                              disabled={busy}
                              onClick={() => void requestToJoin(item)}
                            >
                              {busy
                                ? s.enroll.requesting
                                : item.enrollmentStatus === "rejected"
                                  ? s.enroll.requestAgain
                                  : s.enroll.requestJoin}
                            </button>
                          </div>
                        )}
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}
          </div>
        </div>
      )}
    </main>
  );
}
