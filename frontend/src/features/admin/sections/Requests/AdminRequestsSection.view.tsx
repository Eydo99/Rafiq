import { useCallback, useEffect, useState } from "react";
import type { SupportedLocale } from "../../../../config/env.config";
import type { AdminEnrollmentRequestDto } from "../../../../models/interfaces/admin.dto";
import type { AdminApiService } from "../../../../services/AdminApiService";
import { adminErrorMessage, formatAdminDateTime } from "../../adminFormat";
import type { AdminStrings } from "../../admin.strings";
import {
  AdminBadge,
  AdminErrorState,
  AdminFeedback,
  AdminLoading,
  type BadgeTone,
} from "../../AdminShared";
import styles from "../../AdminPage.module.css";

interface Props {
  readonly service: AdminApiService;
  readonly locale: SupportedLocale;
  readonly s: AdminStrings;
}

type RequestFilter = "" | "pending" | "approved" | "rejected";

const FILTERS: ReadonlyArray<RequestFilter> = [
  "pending",
  "approved",
  "rejected",
  "",
];

const STATUS_TONES: Record<
  AdminEnrollmentRequestDto["status"],
  BadgeTone
> = {
  pending: "warning",
  approved: "success",
  rejected: "danger",
};

export function AdminRequestsSection({ service, locale, s }: Props) {
  const [requests, setRequests] = useState<
    ReadonlyArray<AdminEnrollmentRequestDto>
  >([]);
  const [filter, setFilter] = useState<RequestFilter>("pending");
  const [status, setStatus] = useState<"loading" | "ready" | "error">(
    "loading",
  );
  const [reasons, setReasons] = useState<Record<string, string>>({});
  const [busyId, setBusyId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const loadRequests = useCallback(
    async (statusFilter: RequestFilter) => {
      setStatus("loading");
      setActionError(null);
      try {
        const response = await service.listEnrollmentRequests(statusFilter);
        setRequests(response.items);
        setStatus("ready");
      } catch {
        setStatus("error");
      }
    },
    [service],
  );

  useEffect(() => {
    void loadRequests(filter);
  }, [filter, loadRequests]);

  async function review(
    request: AdminEnrollmentRequestDto,
    decision: "approved" | "rejected",
  ) {
    setBusyId(request.id);
    setActionError(null);
    setFeedback(null);
    try {
      const updated = await service.reviewEnrollmentRequest(
        request.id,
        decision,
        decision === "rejected"
          ? reasons[request.id]?.trim() || undefined
          : undefined,
      );
      setRequests((current) =>
        filter === "" || filter === updated.status
          ? current.map((item) =>
              item.id === updated.id ? updated : item,
            )
          : current.filter((item) => item.id !== updated.id),
      );
      setFeedback(
        decision === "approved"
          ? s.requests.approvedToast(updated.username || request.username)
          : s.requests.rejectedToast(updated.username || request.username),
      );
      setReasons((current) => {
        const next = { ...current };
        delete next[request.id];
        return next;
      });
    } catch (error) {
      setActionError(adminErrorMessage(error, s.actionError));
    } finally {
      setBusyId(null);
    }
  }

  function statusLabel(value: AdminEnrollmentRequestDto["status"]): string {
    return s.requests.statuses[value];
  }

  return (
    <div className={styles.tabStack}>
      <section
        className={styles.panel}
        aria-labelledby="admin-requests-heading"
      >
        <div className={styles.panelHead}>
          <div>
            <h2 id="admin-requests-heading">{s.requests.heading}</h2>
            <p className={styles.panelDescription}>{s.requests.subtitle}</p>
          </div>
        </div>

        <div className={styles.toolbar}>
          <label className={styles.field}>
            {s.requests.filterLabel}
            <select
              className="themed-select"
              value={filter}
              onChange={(event) =>
                setFilter(event.target.value as RequestFilter)
              }
            >
              {FILTERS.map((option) => (
                <option key={option || "all"} value={option}>
                  {option === "" ? s.all : statusLabel(option)}
                </option>
              ))}
            </select>
          </label>
        </div>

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
            onRetry={() => void loadRequests(filter)}
          />
        ) : requests.length === 0 ? (
          <p className={styles.emptyText}>{s.requests.listEmpty}</p>
        ) : (
          <ul className={styles.itemList}>
            {requests.map((item) => {
              const busy = busyId === item.id;
              const reason = reasons[item.id] ?? "";
              return (
                <li className={styles.itemCard} key={item.id}>
                  <div className={styles.itemHead}>
                    <div>
                      <strong className={styles.itemTitle}>
                        @{item.username}
                      </strong>
                      <span className={styles.itemMeta}>{item.email}</span>
                    </div>
                    <div className={styles.itemTags}>
                      <AdminBadge tone={STATUS_TONES[item.status]}>
                        {statusLabel(item.status)}
                      </AdminBadge>
                      <AdminBadge tone="info">
                        {item.courseName}
                        {item.courseCode ? ` · ${item.courseCode}` : ""}
                      </AdminBadge>
                    </div>
                  </div>

                  <div className={styles.itemMetaRow}>
                    <span>
                      {s.requests.requestedLabel}:{" "}
                      {formatAdminDateTime(item.createdAt, locale)}
                    </span>
                    {item.reviewedAt ? (
                      <span>
                        {s.requests.reviewedLabel}:{" "}
                        {formatAdminDateTime(item.reviewedAt, locale)}
                      </span>
                    ) : null}
                  </div>

                  {item.note ? (
                    <p className={styles.bodyText}>
                      {s.requests.noteLabel}: {item.note}
                    </p>
                  ) : null}
                  {item.rejectionReason ? (
                    <p className={styles.bodyText}>
                      {s.requests.rejectionReasonLabel}: {item.rejectionReason}
                    </p>
                  ) : null}

                  {item.status === "pending" ? (
                    <>
                      <label className={styles.field}>
                        {s.requests.rejectionReasonLabel}
                        <input
                          value={reason}
                          placeholder={s.requests.rejectionReasonPlaceholder}
                          onChange={(event) =>
                            setReasons((current) => ({
                              ...current,
                              [item.id]: event.target.value,
                            }))
                          }
                        />
                      </label>
                      <div className={styles.itemActions}>
                        <button
                          type="button"
                          className={styles.primaryBtn}
                          disabled={busy}
                          onClick={() => void review(item, "approved")}
                        >
                          {s.requests.approve}
                        </button>
                        <button
                          type="button"
                          className={styles.dangerBtn}
                          disabled={busy}
                          onClick={() => void review(item, "rejected")}
                        >
                          {s.requests.reject}
                        </button>
                      </div>
                    </>
                  ) : null}
                </li>
              );
            })}
          </ul>
        )}
      </section>
    </div>
  );
}
