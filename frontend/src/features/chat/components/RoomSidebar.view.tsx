import { useChatT } from "../i18n/chat.strings";
import type { ChatRoom } from "../types/chat.types";
import { ChatIcon } from "./ChatIcons";
import { RoomRow } from "./RoomRow.view";
import styles from "./RoomSidebar.module.css";

export interface RoomDisplayItem {
  readonly room: ChatRoom;
  readonly name: string;
  readonly preview?: string;
  readonly timeLabel?: string;
}

interface RoomSidebarProps {
  readonly className?: string;
  readonly currentUserId?: string | null;
  readonly rooms: ReadonlyArray<RoomDisplayItem>;
  readonly selectedRoomId: string | null;
  readonly onSelectRoom: (roomId: string) => void;
}

export function RoomSidebar({
  className,
  currentUserId,
  rooms,
  selectedRoomId,
  onSelectRoom,
}: RoomSidebarProps) {
  const { t } = useChatT();

  const announcements = rooms.filter(
    (r) => r.room.roomType === "ANNOUNCEMENTS",
  );
  const general = rooms.filter((r) => r.room.roomType === "GENERAL");
  const subjects = rooms.filter((r) => r.room.roomType === "SUBJECT");

  return (
    <aside className={styles.sidebar} aria-label={t("rooms")}>
      <div className={styles.header}>
        {className ? (
          <span className={styles.className}>{className}</span>
        ) : null}
        <span className={styles.privacyChip}>
          <ChatIcon name="lock" size={12} />
          <span>{t("onlyYourClass")}</span>
        </span>
      </div>

      {announcements.length > 0 ? (
        <div className={styles.section}>
          {announcements.map((item) => (
            <RoomRow
              key={item.room.id}
              id={item.room.id}
              name={item.name}
              roomType={item.room.roomType}
              lastMessage={item.room.lastMessage}
              currentUserId={currentUserId}
              preview={item.preview}
              timeLabel={item.timeLabel}
              unreadCount={item.room.unreadCount}
              isMuted={item.room.isMuted}
              isLocked={item.room.isLocked}
              isSelected={item.room.id === selectedRoomId}
              onSelect={onSelectRoom}
            />
          ))}
        </div>
      ) : null}

      {general.length > 0 ? (
        <div className={styles.section}>
          {general.map((item) => (
            <RoomRow
              key={item.room.id}
              id={item.room.id}
              name={item.name}
              roomType={item.room.roomType}
              lastMessage={item.room.lastMessage}
              currentUserId={currentUserId}
              preview={item.preview}
              timeLabel={item.timeLabel}
              unreadCount={item.room.unreadCount}
              isMuted={item.room.isMuted}
              isLocked={item.room.isLocked}
              isSelected={item.room.id === selectedRoomId}
              onSelect={onSelectRoom}
            />
          ))}
        </div>
      ) : null}

      {subjects.length > 0 ? (
        <div className={styles.section}>
          <h2 className={styles.sectionLabel}>{t("subjects")}</h2>
          {subjects.map((item) => (
            <RoomRow
              key={item.room.id}
              id={item.room.id}
              name={item.name}
              roomType={item.room.roomType}
              lastMessage={item.room.lastMessage}
              currentUserId={currentUserId}
              preview={item.preview}
              timeLabel={item.timeLabel}
              unreadCount={item.room.unreadCount}
              isMuted={item.room.isMuted}
              isLocked={item.room.isLocked}
              isSelected={item.room.id === selectedRoomId}
              onSelect={onSelectRoom}
            />
          ))}
        </div>
      ) : null}
    </aside>
  );
}
