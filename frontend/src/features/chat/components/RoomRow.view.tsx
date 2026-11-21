import { useChatT } from "../i18n/chat.strings";
import type { ChatRoomType } from "../types/chat.types";
import { ChatIcon } from "./ChatIcons";
import styles from "./RoomRow.module.css";

export interface RoomRowProps {
  readonly id: string;
  readonly name: string;
  readonly roomType: ChatRoomType;
  readonly preview?: string;
  readonly timeLabel?: string;
  readonly unreadCount: number;
  readonly isMuted: boolean;
  readonly isLocked: boolean;
  readonly isSelected: boolean;
  readonly onSelect: (roomId: string) => void;
}

export function RoomRow({
  id,
  name,
  roomType,
  preview,
  timeLabel,
  unreadCount,
  isMuted,
  isLocked,
  isSelected,
  onSelect,
}: RoomRowProps) {
  const { t } = useChatT();
  const cappedUnread = unreadCount > 99 ? "99+" : String(unreadCount);
  const showUnread = !isMuted && unreadCount > 0;
  const iconName = roomType === "ANNOUNCEMENTS" ? "megaphone" : "bubble";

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
        <span className={styles.preview} dir="auto">
          {preview || t("noMessagesYet")}
        </span>
      </span>

      <span className={styles.meta}>
        {timeLabel ? <span className={styles.time}>{timeLabel}</span> : null}
        {isMuted ? (
          <span className={styles.mutedBadge}>
            <ChatIcon name="bellOff" size={12} />
            {unreadCount > 0 ? <span>{cappedUnread}</span> : null}
            <span className={styles.srOnly}>{t("muted")}</span>
          </span>
        ) : showUnread ? (
          <span className={styles.unreadBadge}>{cappedUnread}</span>
        ) : null}
      </span>
    </button>
  );
}
