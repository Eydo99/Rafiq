import { useCallback, useEffect, useState } from "react";
import type { SupportedLocale } from "../../../../config/env.config";
import type {
  AdminModerationDto,
  OpenChatReportDto,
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

export function AdminModerationSection({ service, locale, s }: Props) {
  const [moderation, setModeration] = useState<AdminModerationDto | null>(
    null,
  );
  const [status, setStatus] = useState<"loading" | "ready" | "error">(
    "loading",
  );
  const [deleteMessage, setDeleteMessage] = useState<Record<string, boolean>>(
    {},
  );
  const [busyId, setBusyId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const loadModeration = useCallback(async () => {
    setStatus("loading");
    setActionError(null);
    try {
      const response = await service.getModeration();
      setModeration(response);
      setStatus("ready");
    } catch {
      setStatus("error");
    }
  }, [service]);

  useEffect(() => {
    void loadModeration();
  }, [loadModeration]);

  async function resolveReport(
    report: OpenChatReportDto,
    decision: "ACTIONED" | "DISMISSED",
  ) {
    setBusyId(report.id);
    setActionError(null);
    setFeedback(null);
    try {
      await service.resolveReport(report.id, {
        status: decision,
        deleteMessage:
          decision === "ACTIONED" ? Boolean(deleteMessage[report.id]) : false,
      });
      setModeration((current) =>
        current
          ? {
              ...current,
              openReports: current.openReports.filter(
                (item) => item.id !== report.id,
              ),
            }
          : current,
      );
      setFeedback(
        decision === "ACTIONED"
          ? s.moderation.reportActioned
          : s.moderation.reportDismissed,
      );
    } catch (error) {
      setActionError(adminErrorMessage(error, s.actionError));
    } finally {
      setBusyId(null);
    }
  }

  async function unlockRoom(roomId: string) {
    setBusyId(roomId);
    setActionError(null);
    setFeedback(null);
    try {
      await service.setRoomLocked(roomId, false);
      setModeration((current) =>
        current
          ? {
              ...current,
              lockedRooms: current.lockedRooms.filter(
                (room) => room.id !== roomId,
              ),
            }
          : current,
      );
      setFeedback(s.moderation.roomUnlocked);
    } catch (error) {
      setActionError(adminErrorMessage(error, s.actionError));
    } finally {
      setBusyId(null);
    }
  }

  async function liftMute(muteId: string) {
    setBusyId(muteId);
    setActionError(null);
    setFeedback(null);
    try {
      await service.liftMute(muteId);
      setModeration((current) =>
        current
          ? {
              ...current,
              activeMutes: current.activeMutes.filter(
                (mute) => mute.id !== muteId,
              ),
            }
          : current,
      );
      setFeedback(s.moderation.muteLifted);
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
        aria-labelledby="admin-moderation-heading"
      >
        <div className={styles.panelHead}>
          <div>
            <h2 id="admin-moderation-heading">{s.moderation.heading}</h2>
            <p className={styles.panelDescription}>{s.moderation.subtitle}</p>
          </div>
        </div>

        {feedback ? (
          <AdminFeedback tone="success">{feedback}</AdminFeedback>
        ) : null}
        {actionError ? (
          <AdminFeedback tone="error">{actionError}</AdminFeedback>
        ) : null}

        {status === "loading" && moderation === null ? (
          <AdminLoading label={s.loading} />
        ) : status === "error" && moderation === null ? (
          <AdminErrorState
            message={s.loadError}
            retryLabel={s.retry}
            onRetry={() => void loadModeration()}
          />
        ) : moderation ? (
          <>
            <h3>{s.moderation.reportsHeading}</h3>
            {moderation.openReports.length === 0 ? (
              <p className={styles.emptyText}>
                {s.moderation.reportsEmpty}
              </p>
            ) : (
              <ul className={styles.itemList}>
                {moderation.openReports.map((report) => {
                  const busy = busyId === report.id;
                  return (
                    <li className={styles.itemCard} key={report.id}>
                      <div className={styles.itemHead}>
                        <div>
                          <strong className={styles.itemTitle}>
                            @{report.messageAuthorUsername}
                          </strong>
                          <span className={styles.itemMeta}>
                            {report.courseName} · {report.roomType}
                          </span>
                        </div>
                        <AdminBadge tone="warning">{report.status}</AdminBadge>
                      </div>

                      <div className={styles.quoteBlock}>
                        {report.messageBody}
                      </div>

                      <div className={styles.itemMetaRow}>
                        <span>
                          {s.moderation.reporterLabel}: @
                          {report.reporterUsername}
                        </span>
                        <span>
                          {s.moderation.reasonLabel}: {report.reason}
                        </span>
                        <span>
                          {s.moderation.createdLabel}:{" "}
                          {formatAdminDateTime(report.createdAt, locale)}
                        </span>
                      </div>
                      {report.note ? (
                        <p className={styles.bodyText}>
                          {s.moderation.noteLabel}: {report.note}
                        </p>
                      ) : null}

                      <label className={styles.checkboxField}>
                        <input
                          type="checkbox"
                          checked={Boolean(deleteMessage[report.id])}
                          onChange={(event) =>
                            setDeleteMessage((current) => ({
                              ...current,
                              [report.id]: event.target.checked,
                            }))
                          }
                        />
                        {s.moderation.deleteMessage}
                      </label>

                      <div className={styles.itemActions}>
                        <button
                          type="button"
                          className={styles.primaryBtn}
                          disabled={busy}
                          onClick={() => void resolveReport(report, "ACTIONED")}
                        >
                          {s.moderation.actionReport}
                        </button>
                        <button
                          type="button"
                          className={styles.secondaryBtn}
                          disabled={busy}
                          onClick={() => void resolveReport(report, "DISMISSED")}
                        >
                          {s.moderation.dismissReport}
                        </button>
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}

            <h3>{s.moderation.lockedRoomsHeading}</h3>
            {moderation.lockedRooms.length === 0 ? (
              <p className={styles.emptyText}>
                {s.moderation.lockedRoomsEmpty}
              </p>
            ) : (
              <ul className={styles.itemList}>
                {moderation.lockedRooms.map((room) => {
                  const busy = busyId === room.id;
                  return (
                    <li className={styles.itemCard} key={room.id}>
                      <div className={styles.itemHead}>
                        <div>
                          <strong className={styles.itemTitle}>
                            {room.courseName}
                          </strong>
                          <span className={styles.itemMeta}>
                            {room.roomType} ·{" "}
                            {formatAdminDateTime(room.createdAt, locale)}
                          </span>
                        </div>
                        <button
                          type="button"
                          className={styles.primaryBtn}
                          disabled={busy}
                          onClick={() => void unlockRoom(room.id)}
                        >
                          {s.moderation.unlockRoom}
                        </button>
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}

            <h3>{s.moderation.mutesHeading}</h3>
            {moderation.activeMutes.length === 0 ? (
              <p className={styles.emptyText}>{s.moderation.mutesEmpty}</p>
            ) : (
              <ul className={styles.itemList}>
                {moderation.activeMutes.map((mute) => {
                  const busy = busyId === mute.id;
                  return (
                    <li className={styles.itemCard} key={mute.id}>
                      <div className={styles.itemHead}>
                        <div>
                          <strong className={styles.itemTitle}>
                            @{mute.username}
                          </strong>
                          <span className={styles.itemMeta}>
                            {mute.courseName}
                          </span>
                        </div>
                        <button
                          type="button"
                          className={styles.secondaryBtn}
                          disabled={busy}
                          onClick={() => void liftMute(mute.id)}
                        >
                          {s.moderation.liftMute}
                        </button>
                      </div>
                      <div className={styles.itemMetaRow}>
                        <span>
                          {s.moderation.mutedByLabel}: @
                          {mute.mutedByUsername}
                        </span>
                        {mute.reason ? (
                          <span>
                            {s.moderation.reasonLabel}: {mute.reason}
                          </span>
                        ) : null}
                        <span>
                          {s.moderation.expiresLabel}:{" "}
                          {mute.expiresAt
                            ? formatAdminDateTime(mute.expiresAt, locale)
                            : s.moderation.noExpiry}
                        </span>
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}
          </>
        ) : null}
      </section>
    </div>
  );
}
