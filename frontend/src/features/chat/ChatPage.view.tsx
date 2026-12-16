import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { appPaths } from "../../routing/appPaths";
import { ChatRow } from "./components/ChatRow.view";
import { ConnectionBanner } from "./components/ConnectionBanner.view";
import { MessageComposer } from "./components/MessageComposer.view";
import { MessageList } from "./components/MessageList.view";
import type { RoomDisplayItem } from "./components/RoomSidebar.view";
import { RoomSidebar } from "./components/RoomSidebar.view";
import { useChatSocket } from "./hooks/useChatSocket";
import { setChatUnreadTotal } from "./hooks/useChatUnreadTotal";
import { useRoomMessages } from "./hooks/useRoomMessages";
import { intlLocale, useChatT } from "./i18n/chat.strings";
import { chatApi, ChatUnauthorizedError } from "./services/chatApi";
import {
  DEFAULT_CLASS_ID,
  SUBJECT_NAMES,
  useChatSession,
} from "./services/chatAuth";
import type {
  ChatRoom,
  WsClassSummaryEvent,
  WsErrorEvent,
  WsRoomEvent,
} from "./types/chat.types";
import styles from "./ChatPage.module.css";

interface RoomPreviewState {
  readonly preview: string;
  readonly createdAt: string;
}

export interface ChatPageProps {
  readonly classId?: string;
  readonly className?: string;
  readonly memberCount?: number;
}

export function ChatPage({
  classId = DEFAULT_CLASS_ID,
  className,
  memberCount,
}: ChatPageProps) {
  const { t, locale, dir } = useChatT();
  const { user, isLoading: isSessionLoading } = useChatSession();
  const userId = user?.userId ?? null;

  const [rooms, setRooms] = useState<ChatRoom[]>([]);
  const [roomsError, setRoomsError] = useState<
    "noAuth" | "notMember" | "roomsError" | null
  >(null);
  const [selectedRoomId, setSelectedRoomId] = useState<string | null>(null);
  const [previews, setPreviews] = useState<Record<string, RoomPreviewState>>(
    {},
  );
  const [focusMode, setFocusMode] = useState(false);

  const selectedRoomIdRef = useRef<string | null>(selectedRoomId);
  selectedRoomIdRef.current = selectedRoomId;

  // Load rooms once per classId + userId change; never retry on 401/403
  useEffect(() => {
    setRooms([]);
    setSelectedRoomId(null);
    setRoomsError(null);
    setPreviews({});

    if (!userId) return;

    let cancelled = false;
    chatApi
      .getRooms(classId)
      .then((list) => {
        if (cancelled) return;
        setRooms(list);
        const general =
          list.find((r) => r.roomType === "GENERAL") ?? list[0] ?? null;
        setSelectedRoomId(general ? general.id : null);
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        if (err instanceof ChatUnauthorizedError) {
          setRoomsError(err.statusCode === 401 ? "noAuth" : "notMember");
        } else {
          setRoomsError("roomsError");
        }
      });

    return () => {
      cancelled = true;
    };
  }, [classId, userId]);

  // Sync total unread across non-muted rooms to the exported hook store
  useEffect(() => {
    const total = rooms
      .filter((r) => !r.isMuted)
      .reduce((sum, r) => sum + r.unreadCount, 0);
    setChatUnreadTotal(total);
  }, [rooms]);

  // Refs to forward socket callbacks into useRoomMessages without circular deps
  const roomEventHandlerRef = useRef<(event: WsRoomEvent) => void>(() => {});
  const errorEventHandlerRef = useRef<(event: WsErrorEvent) => void>(() => {});
  const catchUpHandlerRef = useRef<() => Promise<void>>(async () => {});

  const handleClassSummary = useCallback((event: WsClassSummaryEvent) => {
    setPreviews((prev) => ({
      ...prev,
      [event.roomId]: {
        preview: event.preview,
        createdAt: event.createdAt,
      },
    }));

    if (event.roomId !== selectedRoomIdRef.current) {
      setRooms((prev) =>
        prev.map((room) =>
          room.id === event.roomId
            ? { ...room, unreadCount: room.unreadCount + 1 }
            : room,
        ),
      );
    }
  }, []);

  const handleRoomEventBridge = useCallback((event: WsRoomEvent) => {
    roomEventHandlerRef.current(event);
    if (event.eventType === "MESSAGE_CREATED" && event.payload) {
      setPreviews((prev) => ({
        ...prev,
        [event.roomId]: {
          preview: event.payload.body,
          createdAt: event.payload.createdAt,
        },
      }));
    }
  }, []);

  const handleErrorEventBridge = useCallback((event: WsErrorEvent) => {
    errorEventHandlerRef.current(event);
  }, []);

  const handleReconnectBridge = useCallback(() => {
    void catchUpHandlerRef.current();
  }, []);

  const { connectionState, sendMessage: sendViaSocket } = useChatSocket({
    user,
    classId,
    activeRoomId: selectedRoomId,
    onRoomEvent: handleRoomEventBridge,
    onClassSummary: handleClassSummary,
    onErrorEvent: handleErrorEventBridge,
    onReconnect: handleReconnectBridge,
  });

  const roomMessages = useRoomMessages({
    roomId: selectedRoomId,
    user,
    connectionState,
    sendViaSocket,
  });

  roomEventHandlerRef.current = roomMessages.handleRoomEvent;
  errorEventHandlerRef.current = roomMessages.handleErrorEvent;
  catchUpHandlerRef.current = roomMessages.catchUp;

  const handleSelectRoom = useCallback((roomId: string) => {
    setSelectedRoomId(roomId);
    setRooms((prev) =>
      prev.map((r) => (r.id === roomId ? { ...r, unreadCount: 0 } : r)),
    );
  }, []);

  const handleToggleMute = useCallback(() => {
    if (!selectedRoomId) return;
    setRooms((prev) =>
      prev.map((r) =>
        r.id === selectedRoomId ? { ...r, isMuted: !r.isMuted } : r,
      ),
    );
  }, [selectedRoomId]);

  const getRoomName = useCallback(
    (room: ChatRoom): string => {
      if (room.roomType === "ANNOUNCEMENTS") return t("announcements");
      if (room.roomType === "GENERAL") return t("general");
      if (room.subjectId && SUBJECT_NAMES[room.subjectId]) {
        return SUBJECT_NAMES[room.subjectId];
      }
      return t("subjectRoom");
    },
    [t],
  );

  const sidebarItems: RoomDisplayItem[] = useMemo(() => {
    return rooms.map((room) => {
      const p = previews[room.id];
      const timeLabel = p
        ? new Date(p.createdAt).toLocaleTimeString(intlLocale(locale), {
            hour: "2-digit",
            minute: "2-digit",
            hour12: false,
          })
        : undefined;
      return {
        room,
        name: getRoomName(room),
        preview: p?.preview,
        timeLabel,
      };
    });
  }, [rooms, previews, getRoomName, locale]);

  const selectedRoom = useMemo(
    () => rooms.find((r) => r.id === selectedRoomId) ?? null,
    [rooms, selectedRoomId],
  );

  if (isSessionLoading) {
    return (
      <main className={styles.page} dir={dir}>
        <div className={styles.stateCard} role="status">
          <p>{t("checkingSession")}</p>
        </div>
      </main>
    );
  }

  if (!user || roomsError === "noAuth") {
    return (
      <main className={styles.page} dir={dir}>
        <div className={styles.stateCard}>
          <p>{t("noAuth")}</p>
          <Link to={appPaths.login} className={styles.signInLink}>
            {t("signIn")}
          </Link>
        </div>
      </main>
    );
  }

  if (roomsError) {
    return (
      <main className={styles.page} dir={dir}>
        <div className={styles.stateCard} role="alert">
          <p>{t(roomsError)}</p>
        </div>
      </main>
    );
  }

  const activeRoomName = selectedRoom ? getRoomName(selectedRoom) : t("chat");
  const composerPlaceholder =
    selectedRoom?.roomType === "SUBJECT"
      ? t("messageRoomPlaceholder", { room: activeRoomName })
      : t("messagePlaceholder");

  return (
    <main className={styles.page} dir={dir}>
      <ChatRow
        className={className}
        roomTitle={activeRoomName}
        memberCount={memberCount}
        isMuted={selectedRoom?.isMuted ?? false}
        onToggleMute={handleToggleMute}
        focusMode={focusMode}
        onToggleFocus={() => setFocusMode((f) => !f)}
      />

      <ConnectionBanner connectionState={connectionState} />

      <div className={styles.workspace}>
        {!focusMode ? (
          <RoomSidebar
            className={className}
            rooms={sidebarItems}
            selectedRoomId={selectedRoomId}
            onSelectRoom={handleSelectRoom}
          />
        ) : null}

        <section
          className={styles.conversation}
          aria-label={t("conversation", { room: activeRoomName })}
        >
          <MessageList
            roomId={selectedRoomId}
            messages={roomMessages.messages}
            currentUserId={user.userId}
            isLoadingInitial={roomMessages.isLoadingInitial}
            isLoadingEarlier={roomMessages.isLoadingEarlier}
            hasMore={roomMessages.hasMore}
            error={roomMessages.error}
            onLoadEarlier={() => void roomMessages.loadEarlier()}
            onRetry={roomMessages.retryMessage}
          />

          <MessageComposer
            placeholder={composerPlaceholder}
            disabled={connectionState === "offline" || !selectedRoom}
            isLocked={selectedRoom?.isLocked ?? false}
            onSend={roomMessages.sendMessage}
          />
        </section>
      </div>
    </main>
  );
}
