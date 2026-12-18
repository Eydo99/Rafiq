import { useRef, useState } from "react";
import type { SupportedLocale } from "../../../config/env.config";
import type {
  PendingProjectInvitation,
  ProjectInvitationAction,
} from "../services/projectsApi";
import styles from "./ProjectInvitationsCard.module.css";

interface Props {
  locale: SupportedLocale;
  invitations: readonly PendingProjectInvitation[];
  onRespond: (
    projectId: string,
    action: ProjectInvitationAction,
  ) => Promise<void>;
}

interface RowState {
  saving?: ProjectInvitationAction;
  failed?: boolean;
}

export function ProjectInvitationsCard({
  locale,
  invitations,
  onRespond,
}: Props) {
  const responding = useRef(new Set<string>());
  const [rows, setRows] = useState<Partial<Record<string, RowState>>>({});
  const rtl = locale === "ar";
  const t = (en: string, ar: string) => (rtl ? ar : en);

  async function respond(projectId: string, action: ProjectInvitationAction) {
    if (responding.current.has(projectId)) return;
    responding.current.add(projectId);
    setRows((previous) => ({ ...previous, [projectId]: { saving: action } }));
    try {
      await onRespond(projectId, action);
      setRows((previous) => ({ ...previous, [projectId]: undefined }));
    } catch {
      setRows((previous) => ({ ...previous, [projectId]: { failed: true } }));
    } finally {
      responding.current.delete(projectId);
    }
  }

  if (!invitations.length) return null;

  return (
    <section
      className={styles.card}
      aria-labelledby="project-invitations-title"
      dir={rtl ? "rtl" : "ltr"}
      lang={locale}
    >
      <header className={styles.header}>
        <span className={styles.icon} aria-hidden="true">
          ✉
        </span>
        <h2 id="project-invitations-title">
          {t("Project invitations", "دعوات المشاريع")}
        </h2>
        <span className={styles.count}>{invitations.length}</span>
      </header>
      <ul className={styles.list}>
        {invitations.map((invitation) => {
          const row = rows[invitation.projectId];
          const owner = invitation.role === "OWNER";
          return (
            <li
              key={invitation.projectId}
              className={styles.row}
              aria-busy={Boolean(row?.saving)}
            >
              <div className={styles.details}>
                <h3 dir="auto">{invitation.projectTitle}</h3>
                <div className={styles.meta}>
                  <span className={styles.pill}>
                    {invitation.courseCode ? (
                      <bdi>{invitation.courseCode}</bdi>
                    ) : (
                      t("Personal project", "مشروع شخصي")
                    )}
                  </span>
                  <span
                    className={`${styles.pill} ${owner ? styles.owner : ""}`}
                  >
                    {owner && <span aria-hidden="true">★ </span>}
                    {owner ? t("Owner", "مالك") : t("Member", "عضو")}
                  </span>
                  {invitation.invitedByUsername && (
                    <span>
                      {t("Invited by", "دعوة من")}{" "}
                      <bdi>@{invitation.invitedByUsername}</bdi>
                    </span>
                  )}
                </div>
                {row?.failed && (
                  <p className={styles.error} role="alert">
                    {t(
                      "Couldn’t save your response. Please try again.",
                      "تعذّر حفظ ردّك. حاول مرة أخرى.",
                    )}
                  </p>
                )}
              </div>
              <div
                className={styles.actions}
                role="group"
                aria-label={invitation.projectTitle}
              >
                <button
                  type="button"
                  className={styles.accept}
                  disabled={Boolean(row?.saving)}
                  onClick={() => void respond(invitation.projectId, "accept")}
                >
                  {row?.saving === "accept"
                    ? t("Accepting…", "جارٍ القبول…")
                    : t("Accept", "قبول")}
                </button>
                <button
                  type="button"
                  className={styles.decline}
                  disabled={Boolean(row?.saving)}
                  onClick={() => void respond(invitation.projectId, "decline")}
                >
                  {row?.saving === "decline"
                    ? t("Declining…", "جارٍ الرفض…")
                    : t("Decline", "رفض")}
                </button>
              </div>
            </li>
          );
        })}
      </ul>
    </section>
  );
}
