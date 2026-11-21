import { useCallback, useRef, useState } from "react";
import { useChatT } from "../i18n/chat.strings";
import { ChatIcon } from "./ChatIcons";
import styles from "./MessageComposer.module.css";

export const MAX_MESSAGE_LENGTH = 2000;
const SHOW_COUNTER_THRESHOLD = 1800;

export interface MessageComposerProps {
  readonly placeholder?: string;
  readonly disabled?: boolean;
  readonly isLocked?: boolean;
  readonly onSend: (text: string) => void;
}

export function MessageComposer({
  placeholder,
  disabled = false,
  isLocked = false,
  onSend,
}: MessageComposerProps) {
  const { t } = useChatT();
  const [draft, setDraft] = useState("");
  const textareaRef = useRef<HTMLTextAreaElement>(null);

  const trimmed = draft.trim();
  const overLimit = draft.length > MAX_MESSAGE_LENGTH;
  const canSend = !disabled && !isLocked && trimmed.length > 0 && !overLimit;

  const submit = useCallback(() => {
    if (!canSend) return;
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

  return (
    <div className={styles.composer}>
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
