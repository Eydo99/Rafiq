import { useCallback, useEffect, useState } from "react";
import type { SupportedLocale } from "../../config/env.config";
import type { PendingEnrollmentRequestDto } from "../../models/interfaces/classes.dto";
import type { ClassesApiService } from "../../services/ClassesApiService";
import { formatDateTime } from "./dashboardFormat";
import type { DashboardStrings } from "./dashboard.strings";
import styles from "./DashboardPage.module.css";

interface Props {
  readonly service: ClassesApiService;
  readonly courseId: string;
  readonly locale: SupportedLocale;
  readonly s: DashboardStrings;
}

type LoadState = "loading" | "ready" | "error";

export function EnrollmentRequestsPanel({
  service,
  courseId,
  locale,
  s,
}: Props) {
  const [requests, setRequests] = useState<
    ReadonlyArray<PendingEnrollmentRequestDto>
  >([]);
  const [status, setStatus] = useState<LoadState>("loading");
  const [canManage, setCanManage] = useState(false);
  const [reasons, setReasons] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState<{
    readonly id: string;
    readonly decision: "approved" | "rejected";
  } | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const loadRequests = useCallback(async () => {
    if (!courseId) {
      setRequests([]);
      setCanManage(false);
      setStatus("ready");
      return;
    }
    setStatus("loading");
    setActionError(null);
    try {
      const response = await service.listPendingEnrollmentRequests(courseId);
      setCanManage(response.canManage === true);
      setRequests(response.items ?? []);
      setStatus("ready");
    } catch {
      setCanManage(false);
      setRequests([]);
      setStatus("error");
    }
  }, [courseId, service]);

  useEffect(() => {
    setFeedback(null);
    setReasons({});
    setActionError(null);
    void loadRequests();
  }, [loadRequests]);

  async function review(
    request: PendingEnrollmentRequestDto,
    decision: "approved" | "rejected",
  ) {
    if (busy) return;
    setBusy({ id: request.id, decision });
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
        current.filter((item) => item.id !== request.id),
      );
      setFeedback(
        decision === "approved"
          ? s.manage.requestApproved(updated.username || request.username)
          : s.manage.requestRejected(updated.username || request.username),
      );
      setReasons((current) => {
        const next = { ...current };
        delete next[request.id];
        return next;
      });
    } catch {
      setActionError(s.manage.reviewError);
    } finally {
      setBusy(null);
    }
  }

  if (status === "ready" && !canManage) {
    return null;
  }

  return (
    <section className={styles.panel} aria-labelledby="manage-requests-heading">
      <div className={styles.panelHead}>
        <div>
          <h2 id="manage-requests-heading">{s.manage.requestsHeading}</h2>
          <p className={styles.bodyText}>{s.manage.requestsSubtitle}</p>
        </div>
      </div>

      {feedback ? (
        <p className={styles.successText} role="status">
          {feedback}
        </p>
      ) : null}
      {actionError ? (
        <p className={styles.errorText} role="alert">
          {actionError}
        </p>
      ) : null}

      {status === "loading" ? (
        <p role="status" className={styles.stateText}>
          {s.loading}
        </p>
      ) : status === "error" ? (
        <div className={styles.inlineError} role="alert">
          <span>{s.manage.requestsLoadError}</span>
          <button
            type="button"
            className={styles.secondaryBtn}
            onClick={() => void loadRequests()}
          >
            {s.retry}
          </button>
        </div>
      ) : requests.length === 0 ? (
        <p className={styles.emptyText}>{s.manage.requestsEmpty}</p>
      ) : (
        <ul className={styles.entityList}>
          {requests.map((item) => {
            const itemBusy = busy?.id === item.id;
            return (
              <li key={item.id} className={styles.entityItem}>
                <div className={styles.entityInfo}>
                  <strong>@{item.username}</strong>
                  <span className={styles.mutedText}>
                    {s.manage.requestedLabel}:{" "}
                    {formatDateTime(item.createdAt, locale)}
                  </span>
                  {item.note ? (
                    <p className={styles.itemNotes}>
                      {s.manage.requestNoteLabel}: {item.note}
                    </p>
                  ) : null}
                </div>
                <div className={styles.entityInfo}>
                  <label className={styles.field}>
                    <span>{s.manage.rejectionReason}</span>
                    <input
                      value={reasons[item.id] ?? ""}
                      placeholder={s.manage.rejectionReasonPlaceholder}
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
                      disabled={itemBusy}
                      onClick={() => void review(item, "approved")}
                    >
                      {itemBusy && busy?.decision === "approved"
                        ? s.manage.approving
                        : s.manage.approve}
                    </button>
                    <button
                      type="button"
                      className={styles.dangerBtn}
                      disabled={itemBusy}
                      onClick={() => void review(item, "rejected")}
                    >
                      {itemBusy && busy?.decision === "rejected"
                        ? s.manage.rejecting
                        : s.manage.reject}
                    </button>
                  </div>
                </div>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
