import { useChatT } from "../i18n/chat.strings";
import { DevUserSwitcher } from "../services/chatAuth";
import { ChatIcon } from "./ChatIcons";
import styles from "./ChatRow.module.css";

interface ChatRowProps {
  readonly className?: string;
  readonly roomTitle: string;
  readonly memberCount?: number;
  readonly isMuted: boolean;
  readonly onToggleMute: () => void;
  readonly focusMode: boolean;
  readonly onToggleFocus: () => void;
}

export function ChatRow({
  className,
  roomTitle,
  memberCount,
  isMuted,
  onToggleMute,
  focusMode,
  onToggleFocus,
}: ChatRowProps) {
  const { t } = useChatT();

  return (
    <header className={styles.row}>
      {className ? (
        <span className={styles.classBadge}>{className}</span>
      ) : null}

      <div className={styles.titleGroup}>
        <h1 className={styles.roomTitle}>{roomTitle}</h1>
        <span className={styles.subtitle}>
          <ChatIcon name="lock" size={13} />
          <span>
            {memberCount !== undefined
              ? `${t("members", { n: memberCount })} · ${t("onlyYourClass")}`
              : t("onlyYourClass")}
          </span>
        </span>
      </div>

      <div className={styles.actions}>
        <DevUserSwitcher className={styles.devSwitcher} />

        <button
          type="button"
          className={`${styles.iconBtn} ${isMuted ? styles.iconBtnActive : ""}`}
          aria-pressed={isMuted}
          aria-label={t("muteRoom")}
          title={t("muteRoom")}
          onClick={onToggleMute}
        >
          <ChatIcon name={isMuted ? "bellOff" : "bell"} size={18} />
        </button>

        <button
          type="button"
          className={`${styles.iconBtn} ${styles.iconBtnDashed}`}
          disabled
          aria-label={`${t("search")} (${t("soon")})`}
          title={`${t("search")} · ${t("soon")}`}
        >
          <ChatIcon name="search" size={18} />
          <i className={styles.soonTag}>{t("soon")}</i>
        </button>

        <button
          type="button"
          className={styles.iconBtn}
          aria-label={t("roomMenu")}
          title={t("roomMenu")}
          aria-disabled="true"
        >
          <ChatIcon name="more" size={18} />
        </button>

        <label className={styles.focusLabel}>
          <span>{t("focus")}</span>
          <button
            type="button"
            role="switch"
            aria-checked={focusMode}
            aria-label={t("focus")}
            className={`${styles.switch} ${focusMode ? styles.switchOn : ""}`}
            onClick={onToggleFocus}
          >
            <span className={styles.switchThumb} />
          </button>
        </label>
      </div>
    </header>
  );
}
