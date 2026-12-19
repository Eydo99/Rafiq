import { useEffect, useId, useRef, useState, type FormEvent } from "react";
import { intlLocale, useChatT } from "../i18n/chat.strings";
import type { DeadlineAnnouncement } from "../types/chat.types";
import { MAX_MESSAGE_LENGTH } from "./MessageComposer.view";
import styles from "./DeadlineAnnouncementSheet.module.css";

interface DeadlineAnnouncementSheetProps {
  readonly subjects: readonly { id: string; name: string }[];
  readonly memberCount: number;
  readonly onSend: (announcement: DeadlineAnnouncement) => Promise<void>;
  readonly onClose: () => void;
}

export function DeadlineAnnouncementSheet({
  subjects,
  memberCount,
  onSend,
  onClose,
}: DeadlineAnnouncementSheetProps) {
  const { t, locale } = useChatT();
  const headingId = useId();
  const dialogRef = useRef<HTMLDialogElement>(null);
  const headingRef = useRef<HTMLHeadingElement>(null);
  const sendingRef = useRef(false);
  const [title, setTitle] = useState("");
  const [body, setBody] = useState("");
  const [subjectId, setSubjectId] = useState("");
  const [localDeadline, setLocalDeadline] = useState("");
  const [review, setReview] = useState<DeadlineAnnouncement | null>(null);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<
    "deadlineMustBeFuture" | "deadlineSendError" | null
  >(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    dialog?.showModal();
    return () => dialog?.close();
  }, []);

  useEffect(() => {
    if (review) headingRef.current?.focus();
  }, [review]);

  const prepareReview = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const deadline = new Date(localDeadline);
    if (
      !title.trim() ||
      !body.trim() ||
      !subjectId ||
      !Number.isFinite(deadline.getTime())
    )
      return;

    if (deadline.getTime() <= Date.now()) {
      setError("deadlineMustBeFuture");
      return;
    }

    setError(null);
    setReview({
      announcementTitle: title.trim(),
      subjectId,
      deadline: deadline.toISOString(),
      body: body.trim(),
    });
  };

  const confirmSend = async () => {
    if (!review || sendingRef.current) return;
    if (new Date(review.deadline).getTime() <= Date.now()) {
      setError("deadlineMustBeFuture");
      setReview(null);
      return;
    }
    sendingRef.current = true;
    setSending(true);
    setError(null);
    try {
      await onSend(review);
    } catch {
      setError("deadlineSendError");
      return;
    } finally {
      sendingRef.current = false;
      setSending(false);
    }
    onClose();
  };

  return (
    <dialog
      ref={dialogRef}
      className={styles.sheet}
      aria-labelledby={headingId}
      onCancel={(event) => {
        event.preventDefault();
        if (!sendingRef.current) onClose();
      }}
    >
      <h2 id={headingId} ref={headingRef} tabIndex={-1}>
        {review
          ? t("deadlineReviewHeading", { n: memberCount })
          : t("deadlineAnnouncement")}
      </h2>
      {review ? (
        <>
          <dl className={styles.review}>
            <dt>{t("announcementTitle")}</dt>
            <dd dir="auto">{review.announcementTitle}</dd>
            <dt>{t("announcementSubject")}</dt>
            <dd>
              {
                subjects.find((subject) => subject.id === review.subjectId)
                  ?.name
              }
            </dd>
            <dt>{t("announcementDeadline")}</dt>
            <dd>
              <time dateTime={review.deadline}>
                {new Date(review.deadline).toLocaleString(intlLocale(locale), {
                  dateStyle: "medium",
                  timeStyle: "short",
                })}
              </time>
            </dd>
            <dt>{t("message")}</dt>
            <dd dir="auto">{review.body}</dd>
          </dl>
          {error ? <p role="alert">{t(error)}</p> : null}
          <div className={styles.actions}>
            <button
              type="button"
              disabled={sending}
              onClick={() => setReview(null)}
            >
              {t("editAnnouncement")}
            </button>
            <button
              type="button"
              className={styles.primary}
              disabled={sending}
              onClick={() => void confirmSend()}
            >
              {sending ? t("sending") : t("sendToClass")}
            </button>
          </div>
        </>
      ) : (
        <form className={styles.form} onSubmit={prepareReview}>
          <label>
            {t("announcementTitle")}
            <input
              required
              value={title}
              onChange={(event) => setTitle(event.target.value)}
            />
          </label>
          <label>
            {t("announcementSubject")}
            <select
              required
              value={subjectId}
              onChange={(event) => setSubjectId(event.target.value)}
            >
              <option value="">{t("selectAnnouncementSubject")}</option>
              {subjects.map((subject) => (
                <option key={subject.id} value={subject.id}>
                  {subject.name}
                </option>
              ))}
            </select>
          </label>
          <label>
            {t("announcementDeadline")}
            <input
              required
              type="datetime-local"
              value={localDeadline}
              onChange={(event) => {
                setLocalDeadline(event.target.value);
                setError(null);
              }}
            />
          </label>
          {error === "deadlineMustBeFuture" ? (
            <p role="alert">{t(error)}</p>
          ) : null}
          <label>
            {t("message")}
            <textarea
              required
              rows={4}
              dir="auto"
              maxLength={MAX_MESSAGE_LENGTH}
              value={body}
              onChange={(event) => setBody(event.target.value)}
            />
          </label>
          <div className={styles.actions}>
            <button type="button" onClick={onClose}>
              {t("cancel")}
            </button>
            <button
              type="submit"
              className={styles.primary}
              disabled={!title.trim() || !body.trim()}
            >
              {t("reviewAnnouncement")}
            </button>
          </div>
        </form>
      )}
    </dialog>
  );
}
