import { useCallback, useEffect, useRef, useState } from "react";
import type { ChatStringKey } from "../i18n/chat.strings";
import { useChatT } from "../i18n/chat.strings";
import type { SendErrorBanner } from "../types/chat.types";
import { ChatIcon } from "./ChatIcons";
import styles from "./MessageComposer.module.css";

export const MAX_MESSAGE_LENGTH = 2000;
const SHOW_COUNTER_THRESHOLD = 1800;

export interface MessageComposerProps {
  readonly placeholder?: string;
  readonly disabled?: boolean;
  readonly isLocked?: boolean;
  readonly sendError?: SendErrorBanner | null;
  readonly onClearSendError?: () => void;
  readonly onSend: (text: string) => void;
}

export function MessageComposer({
  placeholder,
  disabled = false,
  isLocked = false,
  sendError = null,
  onClearSendError,
  onSend,
}: MessageComposerProps) {
  const { t } = useChatT();
  const [draft, setDraft] = useState("");
  const lastSubmittedRef = useRef("");
  const textareaRef = useRef<HTMLTextAreaElement>(null);

  // Auto-dismiss transient (429 / 400) error banners after 5s and restore draft text
  useEffect(() => {
    if (!sendError) return;
    if (
      (sendError.kind === "rate_limit" || sendError.kind === "blocked_link") &&
      lastSubmittedRef.current
    ) {
      setDraft((curr) => (curr ? curr : lastSubmittedRef.current));
    }
    if (sendError.persistent || !onClearSendError) return;
    const timer = window.setTimeout(() => {
      onClearSendError();
    }, 5000);
    return () => window.clearTimeout(timer);
  }, [sendError, onClearSendError]);

  const trimmed = draft.trim();
  const overLimit = draft.length > MAX_MESSAGE_LENGTH;
  const canSend = !disabled && !isLocked && trimmed.length > 0 && !overLimit;

  const submit = useCallback(() => {
    if (!canSend) return;
    lastSubmittedRef.current = trimmed;
    onSend(trimmed);
    setDraft("");
    if (textareaRef.current) {
      textareaRef.current.style.height = "auto";
    }
  }, [canSend, onSend, trimmed]);

  const handleChange = (event: React.ChangeEvent<HTMLTextAreaElement>) => {
    setDraft(event.target.value);
    const el = event.target;
    el.style.height = "auto";
    el.style.height = `${Math.min(el.scrollHeight, 140)}px`;
  };

  const handleKeyDown = (event: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === "Enter" && !event.shiftKey) {
      event.preventDefault();
      submit();
    }
  };

  if (isLocked) {
    return (
      <div className={styles.composer}>
        <p className={styles.lockedBanner} role="status">
          <ChatIcon name="lock" size={16} />
          <span>{t("roomLocked")}</span>
        </p>
      </div>
    );
  }

  const errorText = sendError
    ? sendError.kind === "rate_limit"
      ? t("slowDown")
      : sendError.kind === "muted"
        ? t("youAreMuted")
        : sendError.message === "blockedLink"
          ? t("blockedLink")
          : sendError.message || t("blockedLink" as ChatStringKey)
    : null;

  return (
    <div className={styles.composer}>
      {sendError && errorText ? (
        <div className={styles.errorBanner} role="alert">
          <span className={styles.errorContent}>
            <ChatIcon name="warn" size={15} />
            <span>{errorText}</span>
          </span>
          {!sendError.persistent && onClearSendError ? (
            <button
              type="button"
              className={styles.errorCloseBtn}
              aria-label={t("close")}
              onClick={onClearSendError}
            >
              ×
            </button>
          ) : null}
        </div>
      ) : null}

      <div className={styles.row}>
        <button
          type="button"
          className={styles.attachBtn}
          disabled
          aria-disabled="true"
          aria-label={t("attach")}
          title={t("attach")}
        >
          <ChatIcon name="clip" size={18} />
        </button>

        <textarea
          ref={textareaRef}
          className={styles.textarea}
          rows={1}
          dir="auto"
          value={draft}
          disabled={disabled}
          placeholder={placeholder ?? t("messagePlaceholder")}
          aria-label={t("message")}
          onChange={handleChange}
          onKeyDown={handleKeyDown}
        />

        <button
          type="button"
          className={styles.sendBtn}
          disabled={!canSend}
          aria-label={t("send")}
          title={t("send")}
          onClick={submit}
        >
          <ChatIcon name="send" size={18} className={styles.flipRtl} />
        </button>
      </div>

      {draft.length >= SHOW_COUNTER_THRESHOLD ? (
        <span
          className={`${styles.counter} ${overLimit ? styles.counterOver : ""}`}
          aria-live="polite"
        >
          {t("charCount", { n: draft.length, max: MAX_MESSAGE_LENGTH })}
        </span>
      ) : null}
    </div>
  );
}
