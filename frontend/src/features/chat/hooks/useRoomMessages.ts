import { useCallback, useEffect, useRef, useState } from "react";
import type { ChatApiClient } from "../services/chatApi";
import { chatApi } from "../services/chatApi";
import type { ChatAuth } from "../services/chatAuth";
import type {
  ChatMessage,
  ConnectionState,
  LocalMessage,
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
  readonly auth: ChatAuth | null;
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
  readonly loadEarlier: () => Promise<void>;
  readonly sendMessage: (body: string) => void;
  readonly retryMessage: (clientMessageId: string) => void;
  readonly handleRoomEvent: (event: WsRoomEvent) => void;
  readonly handleErrorEvent: (event: WsErrorEvent) => void;
  readonly catchUp: () => Promise<void>;
}

export function useRoomMessages({
  roomId,
  auth,
  connectionState,
  sendViaSocket,
  api = chatApi,
}: UseRoomMessagesOptions): UseRoomMessagesResult {
  const [messages, setMessages] = useState<LocalMessage[]>([]);
  const [isLoadingInitial, setIsLoadingInitial] = useState(false);
  const [isLoadingEarlier, setIsLoadingEarlier] = useState(false);
  const [hasMore, setHasMore] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const nextCursorRef = useRef<string | null>(null);
  const loadingEarlierRef = useRef(false);
  const roomIdRef = useRef<string | null>(roomId);
  roomIdRef.current = roomId;

  const messagesRef = useRef<LocalMessage[]>(messages);
  messagesRef.current = messages;

  // Load initial history whenever roomId or auth changes
  useEffect(() => {
    setMessages([]);
    setError(null);
    setHasMore(false);
    nextCursorRef.current = null;
    loadingEarlierRef.current = false;

    if (!roomId || !auth) {
      setIsLoadingInitial(false);
      return;
    }

    let cancelled = false;
    setIsLoadingInitial(true);

    api
      .getHistory(roomId, auth, null, 50)
      .then((page) => {
        if (cancelled) return;
        setMessages(dedupeById(page.messages));
        nextCursorRef.current = page.nextCursor;
        setHasMore(page.hasMore);
      })
      .catch(() => {
        if (cancelled) return;
        setError("historyError");
      })
      .finally(() => {
        if (!cancelled) setIsLoadingInitial(false);
      });

    return () => {
      cancelled = true;
    };
  }, [roomId, auth, api]);

  const loadEarlier = useCallback(async () => {
    if (
      !roomId ||
      !auth ||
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
      const page = await api.getHistory(
        targetRoom,
        auth,
        nextCursorRef.current,
        50,
      );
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
  }, [roomId, auth, hasMore, api]);

  const catchUp = useCallback(async () => {
    const targetRoom = roomIdRef.current;
    if (!targetRoom || !auth) return;

    // Find the last server-confirmed message id
    const confirmed = [...messagesRef.current]
      .reverse()
      .find((m) => !m.localState || m.localState === "sent");

    if (!confirmed) return;

    try {
      const page = await api.getMessagesAfter(
        targetRoom,
        confirmed.id,
        auth,
        50,
      );
      if (roomIdRef.current !== targetRoom) return;
      if (page.messages.length === 0) return;
      setMessages((prev) => dedupeById([...prev, ...page.messages]));
    } catch {
      // Ignore transient catch-up failure
    }
  }, [auth, api]);

  const sendMessage = useCallback(
    (rawBody: string) => {
      const body = rawBody.trim();
      if (!body || !roomId || !auth) return;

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
        senderId: auth.userId,
        senderName: auth.displayName,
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
    [roomId, auth, connectionState, sendViaSocket],
  );

  const retryMessage = useCallback(
    (clientMessageId: string) => {
      if (!roomId || !auth) return;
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
    [roomId, auth, connectionState, sendViaSocket],
  );

  const handleRoomEvent = useCallback((event: WsRoomEvent) => {
    if (!event.payload || event.roomId !== roomIdRef.current) return;
    if (event.eventType !== "MESSAGE_CREATED") return;

    const incoming: ChatMessage & { clientMessageId?: string } = event.payload;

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
  }, []);

  const handleErrorEvent = useCallback((event: WsErrorEvent) => {
    if (!event.clientMessageId) return;
    const reasonKey =
      event.code === "ROOM_LOCKED"
        ? "roomLocked"
        : event.code === "VALIDATION_ERROR"
          ? "errValidation"
          : event.code === "FORBIDDEN"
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
    loadEarlier,
    sendMessage,
    retryMessage,
    handleRoomEvent,
    handleErrorEvent,
    catchUp,
  };
}
