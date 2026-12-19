import { intlLocale, useChatT } from "../i18n/chat.strings";
import type { ChatRoomLastMessage, ChatRoomType } from "../types/chat.types";
import { ChatIcon } from "./ChatIcons";
import styles from "./RoomRow.module.css";

export interface RoomRowProps {
  readonly id: string;
  readonly name: string;
  readonly roomType: ChatRoomType;
  readonly lastMessage?: ChatRoomLastMessage | null;
  readonly currentUserId?: string | null;
  readonly preview?: string;
  readonly timeLabel?: string;
  readonly unreadCount: number;
  readonly isMuted: boolean;
  readonly isLocked: boolean;
  readonly isSelected: boolean;
  readonly onSelect: (roomId: string) => void;
}

function formatSidebarTimestamp(isoDate: string, localeTag: string): string {
  const date = new Date(isoDate);
  if (Number.isNaN(date.getTime())) {
    return "";
  }

  const now = new Date();
  const startOfToday = new Date(
    now.getFullYear(),
    now.getMonth(),
    now.getDate(),
  );
  const startOfDate = new Date(
    date.getFullYear(),
    date.getMonth(),
    date.getDate(),
  );
  const diffDays = Math.round(
    (startOfToday.getTime() - startOfDate.getTime()) / 86_400_000,
  );

  if (diffDays === 0) {
    return date.toLocaleTimeString(localeTag, {
      hour: "2-digit",
      minute: "2-digit",
      hour12: false,
    });
  }

  if (diffDays === 1) {
    return "Yesterday";
  }

  return new Intl.DateTimeFormat("en-US", {
    month: "short",
    day: "numeric",
  }).format(date);
}

export function RoomRow({
  id,
  name,
  roomType,
  lastMessage,
  currentUserId,
  preview,
  timeLabel,
  unreadCount,
  isMuted,
  isLocked,
  isSelected,
  onSelect,
}: RoomRowProps) {
  const { t, locale } = useChatT();
  const cappedUnread = unreadCount > 99 ? "99+" : String(unreadCount);
  const showUnread = !isMuted && unreadCount > 0;
  const iconName = roomType === "ANNOUNCEMENTS" ? "megaphone" : "bubble";

  const resolvedTime = lastMessage
    ? formatSidebarTimestamp(lastMessage.createdAt, intlLocale(locale))
    : timeLabel;

  const renderPreview = () => {
    if (lastMessage) {
      const isOwn = Boolean(
        currentUserId && lastMessage.senderId === currentUserId,
      );
      const senderLabel = isOwn
        ? "You"
        : lastMessage.senderUsername || "Unknown User";

      if (lastMessage.deleted) {
        return (
          <span className={styles.preview}>
            <span className={styles.previewSender}>{senderLabel}:</span>
            <ChatIcon name="ban" size={12} className={styles.deletedIcon} />
            <span className={styles.deletedText}>
              {isOwn ? "You deleted this message" : "This message was deleted"}
            </span>
          </span>
        );
      }

      const trimmedContent = lastMessage.content?.trim() ?? "";
      if (!trimmedContent && lastMessage.hasAttachment) {
        return (
          <span className={styles.preview}>
            <span className={styles.previewSender}>{senderLabel}:</span>
            <span className={styles.previewText}>📎 Attachment</span>
          </span>
        );
      }

      return (
        <span className={styles.preview}>
          <span className={styles.previewSender}>{senderLabel}:</span>
          <span dir="auto" className={styles.previewText}>
            {lastMessage.content ?? ""}
          </span>
        </span>
      );
    }

    return (
      <span className={styles.preview}>
        <span className={styles.previewText} dir="auto">
          {preview || t("noMessagesYet")}
        </span>
      </span>
    );
  };

  return (
    <button
      type="button"
      className={[
        styles.row,
        isSelected ? styles.selected : "",
        roomType === "ANNOUNCEMENTS" ? styles.announcements : "",
      ]
        .filter(Boolean)
        .join(" ")}
      aria-current={isSelected ? "true" : undefined}
      onClick={() => onSelect(id)}
    >
      <span
        className={`${styles.iconTile} ${
          roomType === "ANNOUNCEMENTS" ? styles.iconTileAnnouncements : ""
        }`}
      >
        <ChatIcon name={iconName} size={18} />
      </span>

      <span className={styles.content}>
        <span className={styles.topRow}>
          <span className={styles.nameRow}>
            <span
              className={[
                styles.name,
                showUnread ? styles.nameUnread : "",
                isMuted ? styles.nameMuted : "",
              ]
                .filter(Boolean)
                .join(" ")}
            >
              {name}
            </span>
            {isLocked ? (
              <span title={t("locked")} aria-label={t("locked")}>
                <ChatIcon name="lock" size={13} />
              </span>
            ) : null}
          </span>
          {resolvedTime ? (
            <span className={styles.time}>{resolvedTime}</span>
          ) : null}
        </span>

        <span className={styles.bottomRow}>
          {renderPreview()}
          {isMuted || showUnread ? (
            <span className={styles.badgeWrap}>
              {isMuted ? (
                <span className={styles.mutedBadge}>
                  <ChatIcon name="bellOff" size={12} />
                  {unreadCount > 0 ? <span>{cappedUnread}</span> : null}
                  <span className={styles.srOnly}>{t("muted")}</span>
                </span>
              ) : (
                <span className={styles.unreadBadge}>{cappedUnread}</span>
              )}
            </span>
          ) : null}
        </span>
      </span>
    </button>
  );
}
