import type { ChatStringKey } from "../i18n/chat.strings";
import { intlLocale, useChatT } from "../i18n/chat.strings";
import { devUserInfo } from "../services/chatAuth";
import type { LocalMessage } from "../types/chat.types";
import { ChatIcon } from "./ChatIcons";
import styles from "./MessageBubble.module.css";
import { ReplyQuote } from "./ReplyQuote.view";
import { SystemMessage } from "./SystemMessage.view";
import { VaultCard } from "./VaultCard.view";

export interface MessageBubbleProps {
  readonly message: LocalMessage;
  readonly isOwn: boolean;
  readonly showHeader: boolean;
  readonly isLatestOwn: boolean;
  readonly onRetry?: (clientMessageId: string) => void;
}

function getInitials(name: string): string {
  const parts = name.trim().split(/\s+/);
  if (parts.length >= 2) {
    return `${parts[0][0]}${parts[1][0]}`.toUpperCase();
  }
  return name.slice(0, 2).toUpperCase();
}

export function MessageBubble({
  message,
  isOwn,
  showHeader,
  isLatestOwn,
  onRetry,
}: MessageBubbleProps) {
  const { t, locale } = useChatT();

  if (message.kind === "SYSTEM") {
    return <SystemMessage text={message.body} />;
  }

  if (
    message.status === "DELETED_BY_AUTHOR" ||
    message.status === "REMOVED_BY_MODERATOR"
  ) {
    return (
      <p
        className={`${styles.deletedMessage} ${isOwn ? styles.deletedOwn : ""}`}
      >
        {t("messageRemoved")}
      </p>
    );
  }

  const devInfo = devUserInfo(message.senderId);
  const displayName =
    message.senderName ?? devInfo?.name ?? message.senderId.slice(0, 8);
  const role = message.senderRole ?? devInfo?.role ?? null;

  const formattedTime = new Date(message.createdAt).toLocaleTimeString(
    intlLocale(locale),
    {
      hour: "2-digit",
      minute: "2-digit",
      hour12: false,
    },
  );

  const isAnnouncement = message.kind === "ANNOUNCEMENT";
  const reasonText = message.failReason
    ? t(message.failReason as ChatStringKey)
    : undefined;

  return (
    <article
      className={[
        styles.article,
        isOwn ? styles.own : "",
        showHeader ? "" : styles.grouped,
      ]
        .filter(Boolean)
        .join(" ")}
    >
      {showHeader ? (
        <span
          className={`${styles.avatar} ${isOwn ? styles.avatarOwn : ""}`}
          aria-hidden="true"
        >
          {getInitials(displayName)}
        </span>
      ) : null}

      <div className={styles.bodyCol}>
        {showHeader ? (
          <header className={styles.header}>
            <span className={styles.authorName}>{displayName}</span>
            {role === "LEADER" ? (
              <span className={`${styles.roleLabel} ${styles.roleLeader}`}>
                <ChatIcon name="star" size={11} />
                <span>{t("leader")}</span>
              </span>
            ) : role === "MODERATOR" ? (
              <span className={`${styles.roleLabel} ${styles.roleModerator}`}>
                <ChatIcon name="shield" size={11} />
                <span>{t("moderator")}</span>
              </span>
            ) : null}
            <time className={styles.time} dateTime={message.createdAt}>
              {formattedTime}
            </time>
          </header>
        ) : null}

        <div
          className={[
            styles.bubble,
            isOwn ? styles.bubbleOwn : "",
            isAnnouncement ? styles.bubbleAnnouncement : "",
          ]
            .filter(Boolean)
            .join(" ")}
        >
          {isAnnouncement ? (
            <span className={styles.announcementBadge}>
              <ChatIcon name="megaphone" size={13} />
              <span>{t("announcement")}</span>
            </span>
          ) : null}

          {message.replyTo ? <ReplyQuote replyTo={message.replyTo} /> : null}

          <p className={styles.text} dir="auto">
            {message.body}
          </p>

          {message.attachedItem ? (
            <VaultCard item={message.attachedItem} />
          ) : null}
        </div>

        {message.replyCount && message.replyCount > 0 ? (
          <span className={styles.replyCount}>
            {message.replyCount === 1
              ? t("oneReply")
              : t("replies", { n: message.replyCount })}
          </span>
        ) : null}

        {isOwn && message.localState === "sending" ? (
          <small className={styles.stateRow}>
            <ChatIcon name="clock" size={12} />
            <span>{t("sending")}</span>
          </small>
        ) : null}

        {isOwn && message.localState === "sent" && isLatestOwn ? (
          <small className={styles.stateRow}>
            <ChatIcon name="check" size={12} />
            <span>{t("sent")}</span>
          </small>
        ) : null}

        {isOwn && message.localState === "failed" ? (
          <small className={`${styles.stateRow} ${styles.stateFailed}`}>
            <ChatIcon name="warn" size={12} />
            <span>
              {t("notSent")}
              {reasonText ? ` · ${reasonText}` : ""}
            </span>
            {message.clientMessageId && onRetry ? (
              <button
                type="button"
                className={styles.retryBtn}
                onClick={() => onRetry(message.clientMessageId!)}
              >
                {t("retry")}
              </button>
            ) : null}
          </small>
        ) : null}
      </div>
    </article>
  );
}
