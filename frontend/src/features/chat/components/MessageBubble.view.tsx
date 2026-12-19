import type { CSSProperties } from "react";
import { useEffect, useRef, useState } from "react";
import type { ChatStringKey } from "../i18n/chat.strings";
import { intlLocale, useChatT } from "../i18n/chat.strings";
import type { ChatRole, LocalMessage } from "../types/chat.types";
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
  readonly currentUserRole?: ChatRole | "MEMBER";
  readonly onRetry?: (clientMessageId: string) => void;
  readonly onDelete?: (messageId: string) => void;
  readonly onMuteUser?: (userId: string, displayName: string) => void;
  readonly onUnmuteUser?: (userId: string) => void;
  readonly isPinned?: boolean;
  readonly onTogglePin?: (messageId: string, pinned: boolean) => void;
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
  currentUserRole = "MEMBER",
  onRetry,
  onDelete,
  onMuteUser,
  onUnmuteUser,
  isPinned = false,
  onTogglePin,
}: MessageBubbleProps) {
  const { t, locale } = useChatT();
  const [menuOpen, setMenuOpen] = useState(false);
  const [menuStyle, setMenuStyle] = useState<CSSProperties>({});
  const triggerRef = useRef<HTMLButtonElement>(null);
  const menuRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!menuOpen) return;
    const handleOutside = (event: MouseEvent) => {
      const target = event.target as Node | null;
      if (
        menuRef.current?.contains(target) ||
        triggerRef.current?.contains(target)
      ) {
        return;
      }
      setMenuOpen(false);
    };
    const handleScroll = () => setMenuOpen(false);

    document.addEventListener("mousedown", handleOutside);
    window.addEventListener("scroll", handleScroll, true);
    return () => {
      document.removeEventListener("mousedown", handleOutside);
      window.removeEventListener("scroll", handleScroll, true);
    };
  }, [menuOpen]);

  const toggleMenu = () => {
    if (menuOpen) {
      setMenuOpen(false);
      return;
    }
    const trigger = triggerRef.current;
    if (trigger) {
      const rect = trigger.getBoundingClientRect();
      const estimatedMenuHeight = 160;
      const estimatedMenuWidth = 156;
      const spaceBelow = window.innerHeight - rect.bottom;
      const openUpward =
        spaceBelow < estimatedMenuHeight && rect.top > estimatedMenuHeight;
      const rawLeft = isOwn ? rect.left : rect.right - estimatedMenuWidth;
      const clampedLeft = Math.max(
        8,
        Math.min(rawLeft, window.innerWidth - estimatedMenuWidth - 8),
      );
      setMenuStyle(
        openUpward
          ? {
              bottom: `${window.innerHeight - rect.top + 6}px`,
              left: `${clampedLeft}px`,
            }
          : {
              top: `${rect.bottom + 6}px`,
              left: `${clampedLeft}px`,
            },
      );
    }
    setMenuOpen(true);
  };

  if (message.kind === "SYSTEM") {
    return <SystemMessage text={message.body} />;
  }

  if (
    message.deleted ||
    message.status === "DELETED_BY_AUTHOR" ||
    message.status === "REMOVED_BY_MODERATOR"
  ) {
    return (
      <div
        className={`${styles.deletedRow} ${isOwn ? styles.deletedRowOwn : ""}`}
      >
        <p className={styles.deletedMessage}>
          <ChatIcon name="ban" size={14} />
          <span>
            {isOwn ? "You deleted this message" : "This message was deleted"}
          </span>
        </p>
      </div>
    );
  }

  const displayName =
    message.senderUsername || message.senderName || "Unknown User";
  const role = message.senderRole ?? null;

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

  const canDelete =
    Boolean(onDelete) &&
    !message.id.startsWith("optimistic:") &&
    (isOwn || currentUserRole === "LEADER" || currentUserRole === "MODERATOR");

  const targetRole = role ?? "MEMBER";
  const canMuteOrUnmute =
    !isOwn &&
    (Boolean(onMuteUser) || Boolean(onUnmuteUser)) &&
    ((currentUserRole === "LEADER" && targetRole !== "LEADER") ||
      (currentUserRole === "MODERATOR" && targetRole === "MEMBER"));

  const canTogglePin =
    Boolean(onTogglePin) &&
    !message.id.startsWith("optimistic:") &&
    !message.replyToId &&
    !message.replyTo;
  const hasActions = canDelete || canMuteOrUnmute || canTogglePin;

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

        <div className={styles.bubbleWrap}>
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

            {isAnnouncement && message.classItemId ? (
              <p className={styles.planConfirmation}>
                <ChatIcon name="check" size={14} />
                <span>{t("addedToEveryonePlan")}</span>
              </p>
            ) : null}

            {message.attachedItem ? (
              <VaultCard item={message.attachedItem} />
            ) : null}
          </div>

          {hasActions ? (
            <>
              <button
                ref={triggerRef}
                type="button"
                className={`${styles.menuTrigger} ${
                  menuOpen ? styles.menuTriggerOpen : ""
                }`}
                aria-label={t("messageActions")}
                aria-expanded={menuOpen}
                onClick={toggleMenu}
              >
                <ChatIcon name="more" size={16} />
              </button>

              {menuOpen ? (
                <div
                  ref={menuRef}
                  className={styles.actionMenu}
                  style={menuStyle}
                  role="menu"
                >
                  {canTogglePin ? (
                    <button
                      type="button"
                      role="menuitem"
                      className={styles.actionItem}
                      onClick={() => {
                        setMenuOpen(false);
                        onTogglePin?.(message.id, !isPinned);
                      }}
                    >
                      {t(isPinned ? "unpinAnnouncement" : "pinAnnouncement")}
                    </button>
                  ) : null}
                  {canDelete ? (
                    <button
                      type="button"
                      role="menuitem"
                      className={`${styles.actionItem} ${styles.actionDanger}`}
                      onClick={() => {
                        setMenuOpen(false);
                        onDelete?.(message.id);
                      }}
                    >
                      {t("delete")}
                    </button>
                  ) : null}
                  {canMuteOrUnmute && onMuteUser ? (
                    <button
                      type="button"
                      role="menuitem"
                      className={styles.actionItem}
                      onClick={() => {
                        setMenuOpen(false);
                        onMuteUser(message.senderId, displayName);
                      }}
                    >
                      {t("muteUser")}
                    </button>
                  ) : null}
                  {canMuteOrUnmute && onUnmuteUser ? (
                    <button
                      type="button"
                      role="menuitem"
                      className={styles.actionItem}
                      onClick={() => {
                        setMenuOpen(false);
                        onUnmuteUser(message.senderId);
                      }}
                    >
                      {t("unmuteUser")}
                    </button>
                  ) : null}
                </div>
              ) : null}
            </>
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
