import { useCallback, useEffect, useRef, useState } from "react";
import {
  ensureChatCacheUser,
  getCachedMessages,
  setCachedMessages,
} from "../chatCache";
import type { ChatApiClient } from "../services/chatApi";
import { chatApi } from "../services/chatApi";
import type { ChatUser } from "../services/chatAuth";
import type {
  ChatMessage,
  ChatMessageStatus,
  ConnectionState,
  LocalMessage,
  SendErrorBanner,
  WsErrorEvent,
  WsRoomEvent,
  WsSendMessageRequest,
} from "../types/chat.types";

function generateClientMessageId(): string {
  if (
    typeof crypto !== "undefined" &&
    typeof crypto.randomUUID === "function"
  ) {
    return crypto.randomUUID();
  }
  return `client-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

function dedupeById(list: LocalMessage[]): LocalMessage[] {
  const seen = new Set<string>();
  const result: LocalMessage[] = [];
  for (const msg of list) {
    if (seen.has(msg.id)) continue;
    seen.add(msg.id);
    result.push(msg);
  }
  return result;
}

export interface UseRoomMessagesOptions {
  readonly roomId: string | null;
  readonly user: ChatUser | null;
  readonly connectionState: ConnectionState;
  readonly sendViaSocket: (
    roomId: string,
    req: WsSendMessageRequest,
  ) => boolean;
  readonly api?: ChatApiClient;
}

export interface UseRoomMessagesResult {
  readonly messages: LocalMessage[];
  readonly isLoadingInitial: boolean;
  readonly isLoadingEarlier: boolean;
  readonly hasMore: boolean;
  readonly error: string | null;
  readonly sendError: SendErrorBanner | null;
  readonly clearSendError: () => void;
  readonly loadEarlier: () => Promise<void>;
  readonly sendMessage: (body: string) => void;
  readonly retryMessage: (clientMessageId: string) => void;
  readonly markMessageDeleted: (
    messageId: string,
    status: ChatMessageStatus,
  ) => void;
  readonly markMessageRestored: (
    messageId: string,
    restoredMessage?: LocalMessage | null,
  ) => void;
  readonly handleRoomEvent: (event: WsRoomEvent) => void;
  readonly handleErrorEvent: (event: WsErrorEvent) => void;
  readonly catchUp: () => Promise<void>;
}

export function useRoomMessages({
  roomId,
  user,
  connectionState,
  sendViaSocket,
  api = chatApi,
}: UseRoomMessagesOptions): UseRoomMessagesResult {
  const [messages, setMessages] = useState<LocalMessage[]>(() =>
    roomId ? (getCachedMessages(roomId) ?? []) : [],
  );
  const [isLoadingInitial, setIsLoadingInitial] = useState<boolean>(() => {
    if (!roomId || !user?.userId) return false;
    const cached = getCachedMessages(roomId);
    return !(cached && cached.length > 0);
  });
  const [isLoadingEarlier, setIsLoadingEarlier] = useState(false);
  const [hasMore, setHasMore] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [sendError, setSendError] = useState<SendErrorBanner | null>(null);
  const deletedBodiesRef = useRef<Map<string, string>>(new Map());

  const nextCursorRef = useRef<string | null>(null);
  const loadingEarlierRef = useRef(false);
  const roomIdRef = useRef<string | null>(roomId);
  roomIdRef.current = roomId;

  const messagesRef = useRef<LocalMessage[]>(messages);
  messagesRef.current = messages;

  const userId = user?.userId ?? null;

  // Load initial history whenever roomId or userId changes (SWR with in-memory cache)
  useEffect(() => {
    ensureChatCacheUser(userId);
    setError(null);
    setHasMore(false);
    nextCursorRef.current = null;
    loadingEarlierRef.current = false;

    if (!roomId || !userId) {
      setMessages([]);
      setIsLoadingInitial(false);
      return;
    }

    const cached = getCachedMessages(roomId);
    const hasCache = Boolean(cached && cached.length > 0);
    if (hasCache && cached) {
      setMessages(cached);
      setIsLoadingInitial(false);
    } else {
      setMessages([]);
      setIsLoadingInitial(true);
    }

    let cancelled = false;

    api
      .getHistory(roomId, null, 50)
      .then((page) => {
        if (cancelled) return;
        const fresh = dedupeById(page.messages);
        setMessages(fresh);
        setCachedMessages(roomId, fresh);
        nextCursorRef.current = page.nextCursor;
        setHasMore(page.hasMore);
      })
      .catch(() => {
        if (cancelled) return;
        if (!hasCache) {
          setError("historyError");
        }
      })
      .finally(() => {
        if (!cancelled) setIsLoadingInitial(false);
      });

    return () => {
      cancelled = true;
    };
  }, [roomId, userId, api]);

  // Keep in-memory message cache updated on live sends, receives, deletes, and restores
  useEffect(() => {
    if (!roomId || !userId || messages.length === 0) return;
    if (messages[0].roomId === roomId) {
      setCachedMessages(roomId, messages);
    }
  }, [roomId, userId, messages]);

  const loadEarlier = useCallback(async () => {
    if (
      !roomId ||
      !user ||
      !hasMore ||
      !nextCursorRef.current ||
      loadingEarlierRef.current
    ) {
      return;
    }

    loadingEarlierRef.current = true;
    setIsLoadingEarlier(true);
    const targetRoom = roomId;

    try {
      const page = await api.getHistory(targetRoom, nextCursorRef.current, 50);
      if (roomIdRef.current !== targetRoom) return;
      nextCursorRef.current = page.nextCursor;
      setHasMore(page.hasMore);
      setMessages((prev) => dedupeById([...page.messages, ...prev]));
    } catch {
      // Keep existing messages; allow user to scroll up again
    } finally {
      if (roomIdRef.current === targetRoom) {
        setIsLoadingEarlier(false);
      }
      loadingEarlierRef.current = false;
    }
  }, [roomId, user, hasMore, api]);

  const catchUp = useCallback(async () => {
    const targetRoom = roomIdRef.current;
    if (!targetRoom || !user) return;

    // Find the last server-confirmed message id
    const confirmed = [...messagesRef.current]
      .reverse()
      .find((m) => !m.localState || m.localState === "sent");

    if (!confirmed) return;

    try {
      const page = await api.getMessagesAfter(targetRoom, confirmed.id, 50);
      if (roomIdRef.current !== targetRoom) return;
      if (page.messages.length === 0) return;
      setMessages((prev) => dedupeById([...prev, ...page.messages]));
    } catch {
      // Ignore transient catch-up failure
    }
  }, [user, api]);

  const sendMessage = useCallback(
    (rawBody: string) => {
      const body = rawBody.trim();
      if (!body || !roomId || !user) return;

      const clientMessageId = generateClientMessageId();
      const isOffline = connectionState === "offline";
      const sent = isOffline
        ? false
        : sendViaSocket(roomId, {
            clientMessageId,
            body,
          });

      const optimistic: LocalMessage = {
        id: `optimistic:${clientMessageId}`,
        roomId,
        senderId: user.userId,
        senderName: user.username,
        kind: "TEXT",
        body,
        status: "VISIBLE",
        createdAt: new Date().toISOString(),
        clientMessageId,
        localState: sent ? "sending" : "failed",
        failReason: sent ? undefined : isOffline ? "errOffline" : "errGeneric",
      };

      setMessages((prev) => [...prev, optimistic]);
    },
    [roomId, user, connectionState, sendViaSocket],
  );

  const retryMessage = useCallback(
    (clientMessageId: string) => {
      if (!roomId || !user) return;
      const existing = messagesRef.current.find(
        (m) =>
          m.clientMessageId === clientMessageId && m.localState === "failed",
      );
      if (!existing) return;

      const isOffline = connectionState === "offline";
      const sent = isOffline
        ? false
        : sendViaSocket(roomId, {
            clientMessageId,
            body: existing.body,
          });

      setMessages((prev) =>
        prev.map((m) =>
          m.clientMessageId === clientMessageId
            ? {
                ...m,
                localState: sent ? "sending" : "failed",
                failReason: sent
                  ? undefined
                  : isOffline
                    ? "errOffline"
                    : "errGeneric",
              }
            : m,
        ),
      );
    },
    [roomId, user, connectionState, sendViaSocket],
  );

  const clearSendError = useCallback(() => {
    setSendError(null);
  }, []);

  const markMessageDeleted = useCallback(
    (messageId: string, status: ChatMessageStatus) => {
      setMessages((prev) =>
        prev.map((m) => {
          if (m.id !== messageId) return m;
          if (m.body && !deletedBodiesRef.current.has(messageId)) {
            deletedBodiesRef.current.set(messageId, m.body);
          }
          return { ...m, status, deleted: true, body: "", attachedItem: null };
        }),
      );
    },
    [],
  );

  const markMessageRestored = useCallback(
    (messageId: string, restoredMessage?: LocalMessage | null) => {
      const savedBody = deletedBodiesRef.current.get(messageId);
      setMessages((prev) =>
        prev.map((m) =>
          m.id === messageId
            ? {
                ...m,
                status: "VISIBLE",
                deleted: false,
                body: restoredMessage?.body ?? savedBody ?? m.body,
                attachedItem: restoredMessage?.attachedItem ?? m.attachedItem,
              }
            : m,
        ),
      );
    },
    [],
  );

  const handleRoomEvent = useCallback(
    (event: WsRoomEvent) => {
      if (event.roomId !== roomIdRef.current) return;

      const eventType =
        event.eventType ?? (event as { readonly type?: string }).type;

      if (eventType === "MESSAGE_DELETED" && event.messageId) {
        markMessageDeleted(
          event.messageId,
          event.status ?? "DELETED_BY_AUTHOR",
        );
        return;
      }

      if (eventType === "MESSAGE_RESTORED" && event.messageId) {
        const restoredBody =
          event.payload?.body ?? event.body ?? event.content ?? undefined;
        markMessageRestored(
          event.messageId,
          restoredBody !== undefined
            ? ({
                id: event.messageId,
                roomId: event.roomId,
                senderId: event.payload?.senderId ?? "",
                body: restoredBody,
                createdAt: event.payload?.createdAt ?? "",
                attachedItem: event.payload?.attachedItem ?? null,
              } as LocalMessage)
            : null,
        );
        return;
      }

      if (!event.payload || eventType !== "MESSAGE_CREATED") return;

      const incoming: ChatMessage & { clientMessageId?: string } =
        event.payload;

      setMessages((prev) => {
        // 1. Replace matching optimistic message by clientMessageId
        if (incoming.clientMessageId) {
          const optimisticIndex = prev.findIndex(
            (m) => m.clientMessageId === incoming.clientMessageId,
          );
          if (optimisticIndex !== -1) {
            const next = [...prev];
            next[optimisticIndex] = {
              ...incoming,
              clientMessageId: incoming.clientMessageId,
              localState: "sent",
              failReason: undefined,
            };
            return dedupeById(next);
          }
        }

        // 2. Deduplicate by server id
        if (prev.some((m) => m.id === incoming.id)) {
          return prev;
        }

        return [...prev, incoming];
      });
    },
    [markMessageDeleted, markMessageRestored],
  );

  const handleErrorEvent = useCallback((event: WsErrorEvent) => {
    const code = (event.code ?? "").toUpperCase();
    const msgLower = (event.message ?? "").toLowerCase();

    if (
      code === "RATE_LIMITED" ||
      code === "TOO_MANY_REQUESTS" ||
      code === "429" ||
      msgLower.includes("rate limit")
    ) {
      setSendError({
        kind: "rate_limit",
        message: "slowDown",
        persistent: false,
      });
    } else if (
      code === "BLOCKED_LINK" ||
      (code === "VALIDATION_ERROR" && msgLower.includes("link"))
    ) {
      setSendError({
        kind: "blocked_link",
        message: event.message || "blockedLink",
        persistent: false,
      });
    } else if (
      code === "MUTED" ||
      (code === "FORBIDDEN" && msgLower.includes("muted"))
    ) {
      setSendError({
        kind: "muted",
        message: "youAreMuted",
        persistent: true,
      });
    }

    if (!event.clientMessageId) return;
    const reasonKey =
      code === "ROOM_LOCKED"
        ? "roomLocked"
        : code === "VALIDATION_ERROR"
          ? "errValidation"
          : code === "FORBIDDEN"
            ? "errForbidden"
            : "errGeneric";

    setMessages((prev) =>
      prev.map((m) =>
        m.clientMessageId === event.clientMessageId
          ? {
              ...m,
              localState: "failed",
              failReason: reasonKey,
            }
          : m,
      ),
    );
  }, []);

  return {
    messages,
    isLoadingInitial,
    isLoadingEarlier,
    hasMore,
    error,
    sendError,
    clearSendError,
    loadEarlier,
    sendMessage,
    retryMessage,
    markMessageDeleted,
    markMessageRestored,
    handleRoomEvent,
    handleErrorEvent,
    catchUp,
  };
}
