import {
  useCallback,
  useEffect,
  useId,
  useMemo,
  useRef,
  useState,
} from "react";
import { Link, useSearchParams } from "react-router-dom";
import type { ClassCardDto } from "../../models/interfaces/classes.dto";
import { appPaths } from "../../routing/appPaths";
import { ClassesApiService } from "../../services/ClassesApiService";
import { ChatRow } from "./components/ChatRow.view";
import { ConnectionBanner } from "./components/ConnectionBanner.view";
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
import {
  ensureChatCacheUser,
  getCachedClasses,
  getCachedMessages,
  getCachedRooms,
  getLastSelectedClassId,
  getLastSelectedRoomId,
  setCachedClasses,
  setCachedMessages,
  setCachedRooms,
  setLastSelectedClassId,
  setLastSelectedRoomId,
} from "./chatCache";
import { useChatSocket } from "./hooks/useChatSocket";
import { setChatUnreadTotal } from "./hooks/useChatUnreadTotal";
import { useRoomMessages } from "./hooks/useRoomMessages";
import { usePinnedAnnouncements } from "./hooks/usePinnedAnnouncements";
import { useChatT } from "./i18n/chat.strings";
import {
  chatApi,
  ChatConflictError,
  ChatUnauthorizedError,
} from "./services/chatApi";
import { useChatSession } from "./services/chatAuth";
import type {
  ChatRole,
  ChatRoom,
  LocalMessage,
  MuteDuration,
  WsClassSummaryEvent,
  WsErrorEvent,
  WsRoomEvent,
} from "./types/chat.types";
import styles from "./ChatPage.module.css";

const UNDO_TOAST_DURATION_MS = 5000;

interface UndoToastState {
  readonly id: string;
  readonly roomId: string;
  readonly durationMs: number;
  readonly expiresAt: number;
  readonly originalMessage: LocalMessage | null;
}

export interface ChatPageProps {
  readonly classId?: string;
  readonly className?: string;
  readonly memberCount?: number;
}

const classesApiService = new ClassesApiService();

function filterVisibleRooms(roomList: ReadonlyArray<ChatRoom>): ChatRoom[] {
  return roomList.filter((r) => r.roomType !== "SUBJECT");
}

function resolveInitialRoomId(
  classId: string | null,
  roomList: ReadonlyArray<ChatRoom>,
  preferredRoomId?: string | null,
): string | null {
  const visible = filterVisibleRooms(roomList);
  if (!classId || visible.length === 0) return null;
  if (preferredRoomId && visible.some((r) => r.id === preferredRoomId)) {
    setLastSelectedRoomId(classId, preferredRoomId);
    return preferredRoomId;
  }
  const remembered = getLastSelectedRoomId(classId);
  if (remembered && visible.some((r) => r.id === remembered)) {
    return remembered;
  }
  const general = visible.find((r) => r.roomType === "GENERAL");
  const fallback = general ? general.id : visible[0].id;
  setLastSelectedRoomId(classId, fallback);
  return fallback;
}

export function ChatPage({
  classId: propClassId,
  className: propClassName,
  memberCount,
}: ChatPageProps) {
  const { t, dir } = useChatT();
  const { user, isLoading: isSessionLoading } = useChatSession();
  const userId = user?.userId ?? null;
  const [searchParams, setSearchParams] = useSearchParams();
  const queryClassId = searchParams.get("classId");
  const queryRoomId = searchParams.get("roomId");

  ensureChatCacheUser(userId);

  const [enrolledClasses, setEnrolledClasses] = useState<
    ReadonlyArray<ClassCardDto>
  >(() => getCachedClasses() ?? []);
  const [classesLoaded, setClassesLoaded] = useState<boolean>(
    () => getCachedClasses() !== null,
  );
  const [selectedClassId, setSelectedClassId] = useState<string | null>(() => {
    const cachedClasses = getCachedClasses();
    if (propClassId) return propClassId;
    if (queryClassId) return queryClassId;
    const remembered = getLastSelectedClassId();
    if (
      remembered &&
      (!cachedClasses || cachedClasses.some((c) => c.id === remembered))
    ) {
      return remembered;
    }
    return cachedClasses?.[0]?.id ?? null;
  });

  // Fetch the logged-in user's real enrolled courses from student_course (SWR)
  useEffect(() => {
    if (!userId) {
      setEnrolledClasses([]);
      setClassesLoaded(false);
      return;
    }

    const hadCachedClasses = getCachedClasses() !== null;
    let cancelled = false;
    classesApiService
      .listClasses()
      .then((res) => {
        if (cancelled) return;
        const items = res.items ?? [];
        setEnrolledClasses(items);
        setCachedClasses(items);
        setClassesLoaded(true);
        setSelectedClassId((curr) => {
          let next: string | null = null;
          if (propClassId) {
            next = propClassId;
          } else if (queryClassId && items.some((c) => c.id === queryClassId)) {
            next = queryClassId;
          } else if (curr && items.some((c) => c.id === curr)) {
            next = curr;
          } else {
            const remembered = getLastSelectedClassId();
            if (remembered && items.some((c) => c.id === remembered)) {
              next = remembered;
            } else {
              next = items[0]?.id ?? null;
            }
          }
          if (next) setLastSelectedClassId(next);
          return next;
        });
      })
      .catch(() => {
        if (cancelled) return;
        if (!hadCachedClasses) {
          setEnrolledClasses([]);
          setClassesLoaded(true);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [userId, propClassId, queryClassId]);

  const classId = selectedClassId ?? "";
  const activeClass = useMemo(
    () => enrolledClasses.find((c) => c.id === selectedClassId) ?? null,
    [enrolledClasses, selectedClassId],
  );
  const className =
    propClassName ??
    (activeClass
      ? activeClass.code
        ? `${activeClass.code} · ${activeClass.name}`
        : activeClass.name
      : undefined);

  const [rooms, setRooms] = useState<ChatRoom[]>(() =>
    selectedClassId
      ? filterVisibleRooms(getCachedRooms(selectedClassId) ?? [])
      : [],
  );
  const [isLoadingRooms, setIsLoadingRooms] = useState<boolean>(() => {
    if (!userId || !selectedClassId) return false;
    const cached = filterVisibleRooms(getCachedRooms(selectedClassId) ?? []);
    return cached.length === 0;
  });
  const [roomsError, setRoomsError] = useState<
    "noAuth" | "notMember" | "roomsError" | null
  >(null);
  const [selectedRoomId, setSelectedRoomId] = useState<string | null>(() => {
    if (!selectedClassId) return null;
    const cached = filterVisibleRooms(getCachedRooms(selectedClassId) ?? []);
    return cached.length > 0
      ? resolveInitialRoomId(selectedClassId, cached, queryRoomId)
      : null;
  });

  const handleSelectClass = useCallback(
    (nextClassId: string) => {
      setLastSelectedClassId(nextClassId);
      setSelectedClassId(nextClassId);
      const cached = filterVisibleRooms(getCachedRooms(nextClassId) ?? []);
      if (cached.length > 0) {
        const nextRoomId = resolveInitialRoomId(nextClassId, cached);
        setRooms(
          nextRoomId
            ? cached.map((r) =>
                r.id === nextRoomId ? { ...r, unreadCount: 0 } : r,
              )
            : cached,
        );
        setSelectedRoomId(nextRoomId);
        setIsLoadingRooms(false);
      }
      setSearchParams({ classId: nextClassId }, { replace: true });
    },
    [setSearchParams],
  );
  const [focusMode, setFocusMode] = useState(false);
  const [undoToast, setUndoToast] = useState<UndoToastState | null>(null);
  const handleExpireUndoToast = useCallback(() => {
    setUndoToast(null);
  }, []);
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
    const activeRoom =
      rooms.find((r) => r.id === selectedRoomId) ?? rooms[0] ?? null;
    const roomRole = activeRoom?.currentUserRole?.toUpperCase();
    if (roomRole === "LEADER") return "LEADER";
    if (roomRole === "MODERATOR") return "MODERATOR";
    if (roomRole === "MEMBER") return "MEMBER";

    const roles = user?.roleCodes ?? [];
    if (roles.some((r) => r.toUpperCase().includes("LEADER"))) return "LEADER";
    if (roles.some((r) => r.toUpperCase().includes("MODERATOR"))) {
      return "MODERATOR";
    }
    return "MEMBER";
  }, [rooms, selectedRoomId, user]);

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
    ensureChatCacheUser(userId);
    setPinnedPanelRoomId(null);
    setRoomsError(null);

    if (!userId || !classId) {
      setRooms([]);
      setSelectedRoomId(null);
      setIsLoadingRooms(false);
      return;
    }

    setLastSelectedClassId(classId);

    const cachedRooms = filterVisibleRooms(getCachedRooms(classId) ?? []);
    const hasCache = cachedRooms.length > 0;

    if (hasCache) {
      const nextRoomId = resolveInitialRoomId(
        classId,
        cachedRooms,
        queryRoomId,
      );
      setRooms(
        nextRoomId
          ? cachedRooms.map((r) =>
              r.id === nextRoomId ? { ...r, unreadCount: 0 } : r,
            )
          : cachedRooms,
      );
      setSelectedRoomId((curr) =>
        curr && cachedRooms.some((r) => r.id === curr) ? curr : nextRoomId,
      );
      setIsLoadingRooms(false);
    } else {
      setRooms([]);
      setSelectedRoomId(null);
      setIsLoadingRooms(true);
    }

    let cancelled = false;
    chatApi
      .getRooms(classId)
      .then((rawList) => {
        if (cancelled) return;
        const list = filterVisibleRooms(rawList);
        const currentSelected = selectedRoomIdRef.current;
        const activeRoomId =
          currentSelected && list.some((r) => r.id === currentSelected)
            ? currentSelected
            : resolveInitialRoomId(classId, list, queryRoomId);
        const normalized = activeRoomId
          ? list.map((r) =>
              r.id === activeRoomId ? { ...r, unreadCount: 0 } : r,
            )
          : list;
        setRooms(normalized);
        setCachedRooms(classId, normalized);
        setSelectedRoomId(activeRoomId);
        if (activeRoomId) {
          setLastSelectedRoomId(classId, activeRoomId);
          void chatApi.markRoomRead(activeRoomId).catch(() => {});
        }
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        if (hasCache) {
          // Swallow background refetch errors so cached rooms remain visible
          return;
        }
        if (err instanceof ChatUnauthorizedError) {
          setRoomsError(err.statusCode === 401 ? "noAuth" : "notMember");
        } else {
          setRoomsError("roomsError");
        }
      })
      .finally(() => {
        if (!cancelled) setIsLoadingRooms(false);
      });

    return () => {
      cancelled = true;
    };
  }, [classId, userId, queryRoomId]);

  // Keep in-memory rooms cache synced with live unread/lastMessage updates
  useEffect(() => {
    if (classId && rooms.length > 0 && rooms[0].classId === classId) {
      setCachedRooms(classId, rooms);
    }
  }, [classId, rooms]);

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
    const isOtherRoom = event.roomId !== selectedRoomIdRef.current;
    setRooms((prev) =>
      prev.map((room) =>
        room.id === event.roomId
          ? {
              ...room,
              unreadCount: isOtherRoom
                ? room.unreadCount + 1
                : room.unreadCount,
              lastMessage: {
                id: event.messageId,
                content: event.preview,
                senderId: event.senderId,
                senderUsername: event.senderUsername ?? "Unknown User",
                createdAt: event.createdAt,
                deleted: false,
                hasAttachment: Boolean(event.hasAttachment),
              },
            }
          : room,
      ),
    );
  }, []);

  const handleRoomEventBridge = useCallback(
    (event: WsRoomEvent) => {
      const eventType =
        event.eventType ?? (event as { readonly type?: string }).type;
      roomEventHandlerRef.current(event);
      if (
        event.roomId === selectedRoomIdRef.current &&
        (eventType === "PINS_CHANGED" ||
          eventType === "MESSAGE_DELETED" ||
          eventType === "MESSAGE_RESTORED")
      ) {
        refreshPins();
      }
      if (eventType === "MESSAGE_CREATED" && event.payload) {
        const msg = event.payload;
        setRooms((prev) =>
          prev.map((room) =>
            room.id === event.roomId
              ? {
                  ...room,
                  lastMessage: {
                    id: msg.id,
                    content: msg.body,
                    senderId: msg.senderId,
                    senderUsername:
                      msg.senderUsername ?? msg.senderName ?? "Unknown User",
                    createdAt: msg.createdAt,
                    deleted: false,
                    hasAttachment: Boolean(msg.attachedItem),
                  },
                }
              : room,
          ),
        );
        if (event.roomId === selectedRoomIdRef.current) {
          void chatApi.markRoomRead(event.roomId).catch(() => {});
        } else {
          const cachedMsgs = getCachedMessages(event.roomId);
          if (cachedMsgs && !cachedMsgs.some((m) => m.id === msg.id)) {
            setCachedMessages(event.roomId, [...cachedMsgs, msg]);
          }
        }
      } else if (eventType === "MESSAGE_DELETED") {
        const deletedId = event.messageId ?? event.payload?.id;
        if (deletedId) {
          const deletedStatus = event.status ?? "DELETED_BY_AUTHOR";
          setRooms((prev) =>
            prev.map((room) =>
              room.id === event.roomId && room.lastMessage?.id === deletedId
                ? {
                    ...room,
                    lastMessage: {
                      ...room.lastMessage,
                      deleted: true,
                      content: null,
                      hasAttachment: false,
                    },
                  }
                : room,
            ),
          );
          if (event.roomId !== selectedRoomIdRef.current) {
            const cachedMsgs = getCachedMessages(event.roomId);
            if (cachedMsgs) {
              setCachedMessages(
                event.roomId,
                cachedMsgs.map((m) =>
                  m.id === deletedId
                    ? {
                        ...m,
                        status: deletedStatus,
                        deleted: true,
                        body: "",
                        attachedItem: null,
                      }
                    : m,
                ),
              );
            }
          }
        }
      } else if (eventType === "MESSAGE_RESTORED") {
        const restoredId = event.messageId ?? event.payload?.id;
        const restoredBody =
          event.payload?.body ?? event.body ?? event.content ?? undefined;
        const hasAttachment = Boolean(
          event.payload?.attachedItem ?? event.hasAttachment,
        );
        if (restoredId) {
          if (restoredBody !== undefined) {
            setRooms((prev) =>
              prev.map((room) =>
                room.id === event.roomId && room.lastMessage?.id === restoredId
                  ? {
                      ...room,
                      lastMessage: {
                        ...room.lastMessage,
                        deleted: false,
                        content: restoredBody,
                        hasAttachment,
                      },
                    }
                  : room,
              ),
            );
          }
          if (event.roomId !== selectedRoomIdRef.current) {
            const cachedMsgs = getCachedMessages(event.roomId);
            if (cachedMsgs) {
              setCachedMessages(
                event.roomId,
                cachedMsgs.map((m) =>
                  m.id === restoredId
                    ? {
                        ...m,
                        status: "VISIBLE",
                        deleted: false,
                        body: restoredBody ?? m.body,
                        attachedItem:
                          event.payload?.attachedItem ?? m.attachedItem,
                      }
                    : m,
                ),
              );
            }
          }
        }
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

  const visibleRoomIds = useMemo(() => rooms.map((r) => r.id), [rooms]);

  const { connectionState, sendMessage: sendViaSocket } = useChatSocket({
    user,
    classId,
    activeRoomId: selectedRoomId,
    roomIds: visibleRoomIds,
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

  const handleSelectRoom = useCallback(
    (roomId: string) => {
      if (classId) {
        setLastSelectedRoomId(classId, roomId);
      }
      setSelectedRoomId(roomId);
      setPinnedPanelRoomId(null);
      setRooms((prev) =>
        prev.map((r) => (r.id === roomId ? { ...r, unreadCount: 0 } : r)),
      );
      void chatApi.markRoomRead(roomId).catch(() => {});
    },
    [classId],
  );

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
        setRooms((prev) =>
          prev.map((room) =>
            room.id === selectedRoomId && room.lastMessage?.id === messageId
              ? {
                  ...room,
                  lastMessage: {
                    ...room.lastMessage,
                    deleted: true,
                    content: null,
                    hasAttachment: false,
                  },
                }
              : room,
          ),
        );
        setUndoToast({
          id: messageId,
          roomId: selectedRoomId,
          durationMs: UNDO_TOAST_DURATION_MS,
          expiresAt: Date.now() + UNDO_TOAST_DURATION_MS,
          originalMessage: msg ?? null,
        });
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
    if (!undoToast) return;
    const { roomId: targetRoomId, id: messageId, originalMessage } = undoToast;
    setUndoToast(null);
    try {
      await chatApi.restoreMessage(classId, targetRoomId, messageId);
      if (targetRoomId === selectedRoomIdRef.current) {
        roomMessages.markMessageRestored(messageId, originalMessage);
      }
      const cachedMsgs = getCachedMessages(targetRoomId);
      if (cachedMsgs && originalMessage) {
        setCachedMessages(
          targetRoomId,
          cachedMsgs.map((m) =>
            m.id === messageId
              ? {
                  ...m,
                  status: "VISIBLE",
                  deleted: false,
                  body: originalMessage.body,
                  attachedItem: originalMessage.attachedItem,
                }
              : m,
          ),
        );
      }
      if (originalMessage) {
        setRooms((prev) =>
          prev.map((room) =>
            room.id === targetRoomId && room.lastMessage?.id === messageId
              ? {
                  ...room,
                  lastMessage: {
                    ...room.lastMessage,
                    deleted: false,
                    content: originalMessage.body,
                    hasAttachment: Boolean(originalMessage.attachedItem),
                  },
                }
              : room,
          ),
        );
      }
      if (targetRoomId === announcementRoomId) refreshPins();
    } catch {
      /* ignore expired undo */
    }
  }, [classId, undoToast, roomMessages, announcementRoomId, refreshPins]);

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
      if (room.subjectId) {
        const matched = enrolledClasses.find((c) => c.id === room.subjectId);
        if (matched) return matched.name;
      }
      return t("subjectRoom");
    },
    [t, enrolledClasses],
  );

  const sidebarItems: RoomDisplayItem[] = useMemo(() => {
    return rooms.map((room) => ({
      room,
      name: getRoomName(room),
    }));
  }, [rooms, getRoomName]);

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

  if (classesLoaded && !classId) {
    return (
      <main className={styles.page} dir={dir}>
        <div className={styles.stateCard}>
          <p>{t("notMember")}</p>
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
        classes={enrolledClasses}
        selectedClassId={selectedClassId}
        onSelectClass={handleSelectClass}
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
            currentUserId={userId}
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
            isLoadingRooms={!classesLoaded || isLoadingRooms}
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

      {undoToast ? (
        <UndoToast
          key={undoToast.id}
          id={undoToast.id}
          durationMs={undoToast.durationMs}
          expiresAt={undoToast.expiresAt}
          onUndo={() => void handleUndoDelete()}
          onExpire={handleExpireUndoToast}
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
