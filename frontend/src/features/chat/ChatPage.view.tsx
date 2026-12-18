import {
  useCallback,
  useEffect,
  useId,
  useMemo,
  useRef,
  useState,
} from "react";
import { Link } from "react-router-dom";
import { appPaths } from "../../routing/appPaths";
import { ChatRow } from "./components/ChatRow.view";
import { ConnectionBanner } from "./components/ConnectionBanner.view";
import { DeadlineAnnouncementSheet } from "./components/DeadlineAnnouncementSheet.view";
import { MessageComposer } from "./components/MessageComposer.view";
import { MessageList } from "./components/MessageList.view";
import { MuteUserModal } from "./components/MuteUserModal.view";
import {
  PinnedAnnouncementBar,
  PinnedAnnouncementsPanel,
} from "./components/PinnedAnnouncements.view";
import type { RoomDisplayItem } from "./components/RoomSidebar.view";
import { RoomSidebar } from "./components/RoomSidebar.view";
import { UndoToast } from "./components/UndoToast.view";
import { useChatSocket } from "./hooks/useChatSocket";
import { setChatUnreadTotal } from "./hooks/useChatUnreadTotal";
import { useRoomMessages } from "./hooks/useRoomMessages";
import { usePinnedAnnouncements } from "./hooks/usePinnedAnnouncements";
import { intlLocale, useChatT } from "./i18n/chat.strings";
import {
  chatApi,
  ChatConflictError,
  ChatUnauthorizedError,
} from "./services/chatApi";
import {
  DEFAULT_CLASS_ID,
  SUBJECT_NAMES,
  useChatSession,
} from "./services/chatAuth";
import type {
  ChatRole,
  ChatRoom,
  MuteDuration,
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
  const [deadlineRoomId, setDeadlineRoomId] = useState<string | null>(null);
  const [undoTarget, setUndoTarget] = useState<{
    roomId: string;
    messageId: string;
  } | null>(null);
  const [muteTarget, setMuteTarget] = useState<{
    userId: string;
    displayName: string;
  } | null>(null);
  const [feedbackNotice, setFeedbackNotice] = useState<string | null>(null);
  const [pinnedPanelRoomId, setPinnedPanelRoomId] = useState<string | null>(
    null,
  );
  const pinnedPanelId = useId();
  const openPinsButtonRef = useRef<HTMLButtonElement>(null);
  const conversationRef = useRef<HTMLElement>(null);
  const pinChangesInFlight = useRef(new Set<string>());

  const selectedRoom = rooms.find(
    (room) => room.id === selectedRoomId && room.classId === classId,
  );
  const announcementRoomId =
    selectedRoom?.roomType === "ANNOUNCEMENTS" ? selectedRoom.id : null;
  const {
    messages: pins,
    loading: pinsLoading,
    error: pinsError,
    refresh: refreshPins,
  } = usePinnedAnnouncements(announcementRoomId, userId);
  const pinnedIds = useMemo(
    () => new Set(pins.map((message) => message.id)),
    [pins],
  );
  const pinnedPanelOpen =
    announcementRoomId !== null && pinnedPanelRoomId === announcementRoomId;

  const currentUserRole: ChatRole | "MEMBER" = useMemo(() => {
    const roles = user?.roleCodes ?? [];
    if (roles.some((r) => r.toUpperCase().includes("LEADER"))) return "LEADER";
    if (roles.some((r) => r.toUpperCase().includes("MODERATOR"))) {
      return "MODERATOR";
    }
    return "MEMBER";
  }, [user]);

  const showFeedback = useCallback((text: string) => {
    setFeedbackNotice(text);
    window.setTimeout(() => {
      setFeedbackNotice((curr) => (curr === text ? null : curr));
    }, 4000);
  }, []);

  const handleTogglePin = useCallback(
    async (messageId: string, pinned: boolean) => {
      const pending = pinChangesInFlight.current;
      if (pending.has(messageId)) return;
      pending.add(messageId);
      try {
        if (pinned) {
          await chatApi.pinMessage(messageId);
        } else {
          await chatApi.unpinMessage(messageId);
        }
        refreshPins();
      } catch {
        showFeedback(t("pinChangeError"));
      } finally {
        pending.delete(messageId);
      }
    },
    [refreshPins, showFeedback, t],
  );

  const closePinnedPanel = () => {
    setPinnedPanelRoomId(null);
    (openPinsButtonRef.current ?? conversationRef.current)?.focus();
  };

  const selectedRoomIdRef = useRef<string | null>(selectedRoomId);
  selectedRoomIdRef.current = selectedRoomId;

  // Load rooms once per classId + userId change; never retry on 401/403
  useEffect(() => {
    setRooms([]);
    setSelectedRoomId(null);
    setDeadlineRoomId(null);
    setPinnedPanelRoomId(null);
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

  const handleRoomEventBridge = useCallback(
    (event: WsRoomEvent) => {
      roomEventHandlerRef.current(event);
      if (
        event.roomId === selectedRoomIdRef.current &&
        (event.eventType === "PINS_CHANGED" ||
          event.eventType === "MESSAGE_DELETED" ||
          event.eventType === "MESSAGE_RESTORED")
      ) {
        refreshPins();
      }
      if (event.eventType === "MESSAGE_CREATED" && event.payload) {
        setPreviews((prev) => ({
          ...prev,
          [event.roomId]: {
            preview: event.payload.body,
            createdAt: event.payload.createdAt,
          },
        }));
      }
    },
    [refreshPins],
  );

  const handleErrorEventBridge = useCallback((event: WsErrorEvent) => {
    errorEventHandlerRef.current(event);
  }, []);

  const handleReconnectBridge = useCallback(() => {
    void catchUpHandlerRef.current();
    refreshPins();
  }, [refreshPins]);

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
    setDeadlineRoomId(null);
    setPinnedPanelRoomId(null);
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

  const handleDeleteMessage = useCallback(
    async (messageId: string) => {
      if (!selectedRoomId) return;
      try {
        await chatApi.deleteMessage(classId, selectedRoomId, messageId);
        const msg = roomMessages.messages.find((m) => m.id === messageId);
        const isOwnMsg = msg && userId && msg.senderId === userId;
        roomMessages.markMessageDeleted(
          messageId,
          isOwnMsg ? "DELETED_BY_AUTHOR" : "REMOVED_BY_MODERATOR",
        );
        setUndoTarget({ roomId: selectedRoomId, messageId });
        if (selectedRoomId === announcementRoomId) refreshPins();
      } catch {
        /* ignore failed delete */
      }
    },
    [
      classId,
      selectedRoomId,
      roomMessages,
      userId,
      announcementRoomId,
      refreshPins,
    ],
  );

  const handleUndoDelete = useCallback(async () => {
    if (!undoTarget) return;
    const { roomId: targetRoomId, messageId } = undoTarget;
    setUndoTarget(null);
    try {
      await chatApi.restoreMessage(classId, targetRoomId, messageId);
      roomMessages.markMessageRestored(messageId);
      if (targetRoomId === announcementRoomId) refreshPins();
    } catch {
      /* ignore expired undo */
    }
  }, [classId, undoTarget, roomMessages, announcementRoomId, refreshPins]);

  const handleMuteSubmit = useCallback(
    async (duration: MuteDuration, reason?: string) => {
      if (!muteTarget) return;
      await chatApi.muteUser(classId, {
        userId: muteTarget.userId,
        duration,
        reason,
      });
      showFeedback(t("userMutedSuccess"));
    },
    [classId, muteTarget, showFeedback, t],
  );

  const handleUnmuteUser = useCallback(
    async (targetUserId: string) => {
      try {
        await chatApi.unmuteUser(classId, targetUserId);
        showFeedback(t("userUnmutedSuccess"));
      } catch (err: unknown) {
        if (err instanceof ChatConflictError) {
          showFeedback(t("userNotMuted"));
        }
      }
    },
    [classId, showFeedback, t],
  );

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
  const deadlineSubjects = rooms.flatMap((room) =>
    room.classId === classId && room.roomType === "SUBJECT" && room.subjectId
      ? [{ id: room.subjectId, name: getRoomName(room) }]
      : [],
  );
  const announcementMemberCount = selectedRoom?.announcementMemberCount;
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
          ref={conversationRef}
          tabIndex={-1}
          className={styles.conversation}
          aria-label={t("conversation", { room: activeRoomName })}
        >
          {pins[0] ? (
            <PinnedAnnouncementBar
              latest={pins[0]}
              panelId={pinnedPanelId}
              expanded={pinnedPanelOpen}
              openButtonRef={openPinsButtonRef}
              onOpen={() => {
                setPinnedPanelRoomId(announcementRoomId);
                refreshPins();
              }}
            />
          ) : pinsError && !pinnedPanelOpen ? (
            <p className={styles.pinNotice} role="alert">
              {t("pinnedError")}{" "}
              <button type="button" onClick={refreshPins}>
                {t("retry")}
              </button>
            </p>
          ) : null}
          <MessageList
            roomId={selectedRoomId}
            messages={roomMessages.messages}
            currentUserId={user.userId}
            currentUserRole={currentUserRole}
            isLoadingInitial={roomMessages.isLoadingInitial}
            isLoadingEarlier={roomMessages.isLoadingEarlier}
            hasMore={roomMessages.hasMore}
            error={roomMessages.error}
            onLoadEarlier={() => void roomMessages.loadEarlier()}
            onRetry={roomMessages.retryMessage}
            onDeleteMessage={(id) => void handleDeleteMessage(id)}
            onMuteUser={(uid, name) =>
              setMuteTarget({ userId: uid, displayName: name })
            }
            onUnmuteUser={(uid) => void handleUnmuteUser(uid)}
            pinnedIds={pinnedIds}
            onTogglePin={
              selectedRoom?.canPinAnnouncements && !pinsLoading && !pinsError
                ? (id, pinned) => void handleTogglePin(id, pinned)
                : undefined
            }
          />

          {announcementRoomId && !selectedRoom?.canPostAnnouncements ? (
            <p className={styles.postingNotice}>
              {t("announcementPostingRestricted")}
            </p>
          ) : (
            <MessageComposer
              placeholder={composerPlaceholder}
              disabled={connectionState === "offline" || !selectedRoom}
              isLocked={selectedRoom?.isLocked ?? false}
              sendError={roomMessages.sendError}
              onClearSendError={roomMessages.clearSendError}
              onSend={roomMessages.sendMessage}
            />
          )}
          {announcementRoomId &&
          selectedRoom?.canPostAnnouncements &&
          !selectedRoom.isLocked &&
          announcementMemberCount != null &&
          deadlineSubjects.length > 0 ? (
            <div className={styles.deadlineAction}>
              <button
                type="button"
                disabled={connectionState === "offline"}
                onClick={() => setDeadlineRoomId(announcementRoomId)}
              >
                {t("deadlineAnnouncement")}
              </button>
              {deadlineRoomId === announcementRoomId ? (
                <DeadlineAnnouncementSheet
                  subjects={deadlineSubjects}
                  memberCount={announcementMemberCount}
                  onClose={() => setDeadlineRoomId(null)}
                  onSend={async (announcement) => {
                    const message = await chatApi.sendDeadlineAnnouncement(
                      announcementRoomId,
                      announcement,
                    );
                    if (selectedRoomIdRef.current === announcementRoomId) {
                      handleRoomEventBridge({
                        eventType: "MESSAGE_CREATED",
                        roomId: announcementRoomId,
                        payload: message,
                      });
                    }
                  }}
                />
              ) : null}
            </div>
          ) : null}
        </section>
        {pinnedPanelOpen ? (
          <PinnedAnnouncementsPanel
            id={pinnedPanelId}
            messages={pins}
            loading={pinsLoading}
            error={pinsError}
            onClose={closePinnedPanel}
            onRetry={refreshPins}
            onUnpin={
              selectedRoom?.canPinAnnouncements && !pinsError
                ? (id) => void handleTogglePin(id, false)
                : undefined
            }
          />
        ) : null}
      </div>

      {undoTarget ? (
        <UndoToast
          messageId={undoTarget.messageId}
          onUndo={() => void handleUndoDelete()}
          onExpire={() => setUndoTarget(null)}
        />
      ) : null}

      {muteTarget ? (
        <MuteUserModal
          targetUserName={muteTarget.displayName}
          onMute={handleMuteSubmit}
          onUnmute={() => handleUnmuteUser(muteTarget.userId)}
          onClose={() => setMuteTarget(null)}
        />
      ) : null}

      {feedbackNotice ? (
        <div
          role="status"
          aria-live="polite"
          style={{
            position: "fixed",
            insetBlockEnd: "24px",
            insetInlineEnd: "24px",
            zIndex: 65,
            padding: "10px 16px",
            borderRadius: "10px",
            border: "2px solid var(--stitch)",
            background: "var(--surface)",
            color: "var(--text)",
            boxShadow: "3px 3px 0 var(--stitch)",
            fontSize: "0.875rem",
            fontWeight: 600,
          }}
        >
          {feedbackNotice}
        </div>
      ) : null}
    </main>
  );
}
