import { useCallback, useEffect, useState } from "react";
import type { SupportedLocale } from "../../../../config/env.config";
import { sanitizeHref } from "../../../../config/security.util";
import type {
  AdminClassDto,
  AdminResourceDto,
} from "../../../../models/interfaces/admin.dto";
import type { AdminApiService } from "../../../../services/AdminApiService";
import { adminErrorMessage, formatAdminDateTime } from "../../adminFormat";
import type { AdminStrings } from "../../admin.strings";
import {
  AdminBadge,
  AdminErrorState,
  AdminFeedback,
  AdminLoading,
} from "../../AdminShared";
import styles from "../../AdminPage.module.css";

interface Props {
  readonly service: AdminApiService;
  readonly locale: SupportedLocale;
  readonly s: AdminStrings;
}

export function AdminResourcesSection({ service, locale, s }: Props) {
  const [resources, setResources] = useState<
    ReadonlyArray<AdminResourceDto>
  >([]);
  const [classes, setClasses] = useState<ReadonlyArray<AdminClassDto>>([]);
  const [status, setStatus] = useState<"loading" | "ready" | "error">(
    "loading",
  );
  const [search, setSearch] = useState("");
  const [courseFilter, setCourseFilter] = useState("");
  const [cachedOnly, setCachedOnly] = useState(false);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const loadResources = useCallback(
    async (q: string, courseId: string, onlyCached: boolean) => {
      setStatus("loading");
      setActionError(null);
      try {
        const response = await service.listResources({
          q: q || undefined,
          courseId: courseId || undefined,
          cachedOnly: onlyCached || undefined,
        });
        setResources(response.items);
        setStatus("ready");
      } catch {
        setStatus("error");
      }
    },
    [service],
  );

  useEffect(() => {
    void loadResources("", "", false);
    void service
      .listClasses()
      .then((response) => setClasses(response.items))
      .catch(() => setClasses([]));
  }, [loadResources, service]);

  function handleSearch(event: React.FormEvent) {
    event.preventDefault();
    setFeedback(null);
    void loadResources(search.trim(), courseFilter, cachedOnly);
  }

  function toggleCachedOnly(next: boolean) {
    setCachedOnly(next);
    setFeedback(null);
    void loadResources(search.trim(), courseFilter, next);
  }

  async function toggleRelease(item: AdminResourceDto) {
    setBusyId(item.id);
    setActionError(null);
    setFeedback(null);
    try {
      const updated = await service.setResourceRelease(item.id, !item.released);
      setResources((current) =>
        current.map((entry) => (entry.id === updated.id ? updated : entry)),
      );
      setFeedback(
        updated.released
          ? s.resources.releasePublished(updated.title)
          : s.resources.releaseUnpublished(updated.title),
      );
    } catch (error) {
      setActionError(adminErrorMessage(error, s.actionError));
    } finally {
      setBusyId(null);
    }
  }

  async function purgeCache(item: AdminResourceDto) {
    setBusyId(item.id);
    setActionError(null);
    setFeedback(null);
    try {
      await service.evictResourceCache(item.id);
      setResources((current) => {
        const next = current.map((entry) =>
          entry.id === item.id
            ? { ...entry, cached: false, cachedBytes: null, cachedAt: null }
            : entry,
        );
        return cachedOnly ? next.filter((entry) => entry.cached) : next;
      });
      setFeedback(s.resources.cachePurged(item.title));
    } catch (error) {
      setActionError(adminErrorMessage(error, s.actionError));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className={styles.tabStack}>
      <section
        className={styles.panel}
        aria-labelledby="admin-resources-heading"
      >
        <div className={styles.panelHead}>
          <div>
            <h2 id="admin-resources-heading">{s.resources.heading}</h2>
            <p className={styles.panelDescription}>{s.resources.subtitle}</p>
          </div>
        </div>

        <form className={styles.toolbar} onSubmit={handleSearch}>
          <label className={styles.field}>
            {s.resources.searchLabel}
            <input
              type="search"
              value={search}
              placeholder={s.resources.searchPlaceholder}
              onChange={(event) => setSearch(event.target.value)}
            />
          </label>
          <label className={styles.field}>
            {s.resources.courseFilterLabel}
            <select
              className="themed-select"
              value={courseFilter}
              onChange={(event) => setCourseFilter(event.target.value)}
            >
              <option value="">{s.resources.allCourses}</option>
              {classes.map((course) => (
                <option key={course.id} value={course.id}>
                  {course.name}
                </option>
              ))}
            </select>
          </label>
          <label className={styles.checkboxField}>
            <input
              type="checkbox"
              checked={cachedOnly}
              onChange={(event) => toggleCachedOnly(event.target.checked)}
            />
            {s.resources.cachedOnly}
          </label>
          <div className={styles.fieldActions}>
            <button type="submit" className={styles.primaryBtn}>
              {s.apply}
            </button>
          </div>
        </form>

        {feedback ? (
          <AdminFeedback tone="success">{feedback}</AdminFeedback>
        ) : null}
        {actionError ? (
          <AdminFeedback tone="error">{actionError}</AdminFeedback>
        ) : null}

        {status === "loading" ? (
          <AdminLoading label={s.loading} />
        ) : status === "error" ? (
          <AdminErrorState
            message={s.loadError}
            retryLabel={s.retry}
            onRetry={() =>
              void loadResources(search.trim(), courseFilter, cachedOnly)
            }
          />
        ) : resources.length === 0 ? (
          <p className={styles.emptyText}>{s.resources.listEmpty}</p>
        ) : (
          <ul className={styles.itemList}>
            {resources.map((item) => {
              const busy = busyId === item.id;
              const safeUrl = item.resourceUrl
                ? sanitizeHref(item.resourceUrl)
                : "#";
              return (
                <li className={styles.itemCard} key={item.id}>
                  <div className={styles.itemHead}>
                    <div>
                      <strong className={styles.itemTitle}>{item.title}</strong>
                      <span className={styles.itemMeta}>
                        {item.courseName}
                        {item.courseCode ? ` · ${item.courseCode}` : ""} ·{" "}
                        {item.kind}
                      </span>
                    </div>
                    <div className={styles.itemTags}>
                      <AdminBadge
                        tone={item.released ? "success" : "warning"}
                      >
                        {item.released
                          ? s.resources.published
                          : s.resources.unpublished}
                      </AdminBadge>
                      <AdminBadge tone={item.cached ? "info" : "neutral"}>
                        {item.cached
                          ? s.resources.cachedBadge
                          : s.resources.notCachedBadge}
                      </AdminBadge>
                    </div>
                  </div>

                  <div className={styles.itemMetaRow}>
                    <span>
                      {s.resources.createdLabel}:{" "}
                      {formatAdminDateTime(item.createdAt, locale)}
                    </span>
                    {item.cached && item.cachedAt ? (
                      <span>
                        {s.resources.cachedAtLabel}:{" "}
                        {formatAdminDateTime(item.cachedAt, locale)}
                      </span>
                    ) : null}
                  </div>

                  <div className={styles.itemActions}>
                    <button
                      type="button"
                      className={
                        item.released
                          ? styles.secondaryBtn
                          : styles.primaryBtn
                      }
                      disabled={busy}
                      onClick={() => void toggleRelease(item)}
                    >
                      {item.released
                        ? s.resources.unpublish
                        : s.resources.publish}
                    </button>
                    {item.cached ? (
                      <button
                        type="button"
                        className={styles.dangerBtn}
                        disabled={busy}
                        onClick={() => void purgeCache(item)}
                      >
                        {s.resources.purgeCache}
                      </button>
                    ) : null}
                    {item.resourceUrl ? (
                      <a
                        className={styles.inlineLink}
                        href={safeUrl}
                        target="_blank"
                        rel="noreferrer noopener"
                      >
                        {s.resources.openLink}
                      </a>
                    ) : null}
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </section>
    </div>
  );
}
