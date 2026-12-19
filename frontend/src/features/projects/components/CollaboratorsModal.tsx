import { useRef, useState } from "react";
import type { FormEvent } from "react";
import { ApiNetworkError } from "../../../services/HttpClient";
import type { ProjectDetail, WorkspaceMember } from "../services/projectsApi";
import type { ProjectMemberRole } from "../types/project.types";
import { ProjectWorkspaceDialog } from "./ProjectWorkspaceDialog";
import type { WorkspaceText } from "./ProjectWorkspaceDialog";
import styles from "../pages/ProjectWorkspacePage.module.css";

interface Props {
  project: ProjectDetail;
  userId: string;
  onClose: () => void;
  onInvite: (username: string, role: ProjectMemberRole) => Promise<void>;
  onRemove: (userId: string) => Promise<void>;
  t: WorkspaceText;
}

export function CollaboratorsModal({
  project,
  userId,
  onClose,
  onInvite,
  onRemove,
  t,
}: Props) {
  const [username, setUsername] = useState("");
  const [role, setRole] = useState<ProjectMemberRole>("MEMBER");
  const [busy, setBusy] = useState<string>();
  const [feedback, setFeedback] = useState<{
    text: string;
    error: boolean;
    row?: string;
  }>();
  const locked = useRef(false);
  const owner = project.viewerRole === "OWNER";
  const acceptedOwners = project.members.filter(
    (member) => member.role === "OWNER" && member.status === "ACCEPTED",
  ).length;

  async function run(id: string, action: () => Promise<string>) {
    if (locked.current) return;
    locked.current = true;
    setBusy(id);
    setFeedback(undefined);
    try {
      setFeedback({ text: await action(), error: false });
    } catch (error) {
      const body =
        error instanceof ApiNetworkError
          ? (error.responseBody as { code?: string } | undefined)
          : undefined;
      const messages: Record<string, string> = {
        USER_NOT_FOUND: t(
          "No user found with that username.",
          "لم يُعثر على مستخدم بهذا الاسم.",
        ),
        ALREADY_MEMBER: t(
          "That user is already a collaborator.",
          "هذا المستخدم متعاون بالفعل.",
        ),
        ALREADY_INVITED: t(
          "That user already has a pending invitation.",
          "لدى هذا المستخدم دعوة معلّقة بالفعل.",
        ),
      };
      setFeedback({
        text:
          messages[body?.code ?? ""] ??
          t(
            "Couldn’t complete the action. Try again.",
            "تعذّر تنفيذ الإجراء. حاول مرة أخرى.",
          ),
        error: true,
        row: id === "invite" ? undefined : id,
      });
    } finally {
      locked.current = false;
      setBusy(undefined);
    }
  }

  function invite(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const handle = username.trim().replace(/^@/, "").trim();
    if (!handle || handle.length > 30) {
      setFeedback({
        text: t("Enter a valid username.", "أدخل اسم مستخدم صالحًا."),
        error: true,
      });
      return;
    }
    void run("invite", async () => {
      await onInvite(handle, role);
      setUsername("");
      return t(
        `Invitation sent to @${handle}.`,
        `أُرسلت الدعوة إلى @${handle}.`,
      );
    });
  }

  function remove(member: WorkspaceMember) {
    void run(member.userId, async () => {
      await onRemove(member.userId);
      return member.status === "PENDING"
        ? t("Invitation canceled.", "أُلغيت الدعوة.")
        : t("Collaborator removed.", "أُزيل المتعاون.");
    });
  }

  return (
    <ProjectWorkspaceDialog
      title={t("Collaborators", "المتعاونون")}
      busy={Boolean(busy)}
      onClose={onClose}
      t={t}
    >
      {owner && (
        <form className={styles.inviteForm} onSubmit={invite}>
          <label>
            {t("Username", "اسم المستخدم")}
            <input
              className={styles.field}
              value={username}
              dir="ltr"
              required
              maxLength={31}
              placeholder="@username"
              disabled={Boolean(busy)}
              onChange={(event) => setUsername(event.target.value)}
            />
          </label>
          <label>
            {t("Role", "الدور")}
            <select
              className={styles.field}
              value={role}
              disabled={Boolean(busy)}
              onChange={(event) =>
                setRole(event.target.value as ProjectMemberRole)
              }
            >
              <option value="MEMBER">{t("Member", "عضو")}</option>
              <option value="OWNER">{t("Owner", "مالك")}</option>
            </select>
          </label>
          <button
            type="submit"
            className={`${styles.button} ${styles.primary}`}
            disabled={Boolean(busy)}
          >
            {busy === "invite"
              ? t("Sending…", "جارٍ الإرسال…")
              : t("Send invite", "إرسال الدعوة")}
          </button>
        </form>
      )}
      {feedback && !feedback.row && (
        <p
          className={styles.feedback}
          role={feedback.error ? "alert" : "status"}
        >
          {feedback.text}
        </p>
      )}
      <ul className={styles.members}>
        {project.members
          .filter((member) => owner || member.status === "ACCEPTED")
          .map((member) => {
            const pending = member.status === "PENDING";
            const lastOwner =
              !pending && member.role === "OWNER" && acceptedOwners <= 1;
            return (
              <li key={member.userId}>
                <div className={styles.memberRow}>
                  <span className={styles.avatar} aria-hidden="true">
                    {member.username.charAt(0).toUpperCase()}
                  </span>
                  <bdi className={styles.memberName}>@{member.username}</bdi>
                  <span className={styles.pill}>
                    {member.role === "OWNER"
                      ? t("Owner", "مالك")
                      : t("Member", "عضو")}
                  </span>
                  {pending && (
                    <span className={styles.pill}>{t("Pending", "معلّقة")}</span>
                  )}
                  {owner && member.userId !== userId && !lastOwner && (
                    <button
                      type="button"
                      className={styles.button}
                      disabled={Boolean(busy)}
                      onClick={() => remove(member)}
                    >
                      {busy === member.userId
                        ? t("Saving…", "جارٍ الحفظ…")
                        : pending
                          ? t("Cancel invite", "إلغاء الدعوة")
                          : t("Remove", "إزالة")}
                    </button>
                  )}
                </div>
                {feedback?.row === member.userId && (
                  <p className={styles.feedback} role="alert">
                    {feedback.text}
                  </p>
                )}
              </li>
            );
          })}
      </ul>
    </ProjectWorkspaceDialog>
  );
}
