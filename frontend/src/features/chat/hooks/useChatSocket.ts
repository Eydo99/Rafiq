import { useCallback, useEffect, useRef, useState } from "react";
import { ChatSocketClient } from "../services/chatSocket";
import type { ChatUser } from "../services/chatAuth";
import type {
  ConnectionState,
  WsClassSummaryEvent,
  WsErrorEvent,
  WsRoomEvent,
  WsSendMessageRequest,
} from "../types/chat.types";

const PROLONGED_DISCONNECT_ATTEMPTS = 4;

export interface UseChatSocketOptions {
  readonly user: ChatUser | null;
  readonly classId: string;
  readonly activeRoomId: string | null;
  readonly roomIds?: ReadonlyArray<string>;
  readonly onRoomEvent: (event: WsRoomEvent) => void;
  readonly onClassSummary: (event: WsClassSummaryEvent) => void;
  readonly onErrorEvent: (event: WsErrorEvent) => void;
  readonly onReconnect: () => void;
}

export interface UseChatSocketResult {
  readonly connectionState: ConnectionState;
  readonly sendMessage: (
    roomId: string,
    request: WsSendMessageRequest,
  ) => boolean;
}

export function useChatSocket({
  user,
  classId,
  activeRoomId,
  roomIds,
  onRoomEvent,
  onClassSummary,
  onErrorEvent,
  onReconnect,
}: UseChatSocketOptions): UseChatSocketResult {
  const [connectionState, setConnectionState] = useState<ConnectionState>(() =>
    typeof navigator !== "undefined" && navigator.onLine === false
      ? "offline"
      : "connecting",
  );

  const clientRef = useRef<ChatSocketClient | null>(null);
  const callbacksRef = useRef({
    onRoomEvent,
    onClassSummary,
    onErrorEvent,
    onReconnect,
  });
  callbacksRef.current = {
    onRoomEvent,
    onClassSummary,
    onErrorEvent,
    onReconnect,
  };

  const effectiveRoomIds =
    roomIds && roomIds.length > 0
      ? roomIds
      : activeRoomId
        ? [activeRoomId]
        : [];
  const roomIdsKey = effectiveRoomIds.join(",");

  const roomIdsRef = useRef<ReadonlyArray<string>>(effectiveRoomIds);
  roomIdsRef.current = effectiveRoomIds;

  const classIdRef = useRef<string>(classId);
  classIdRef.current = classId;

  useEffect(() => {
    if (!user?.userId) {
      setConnectionState("offline");
      return;
    }

    let cancelled = false;

    const socket = new ChatSocketClient({
      onConnect: (isReconnect) => {
        if (cancelled) return;
        setConnectionState("connected");
        if (isReconnect) {
          callbacksRef.current.onReconnect();
        }
      },
      onDisconnect: (attempt) => {
        if (cancelled) return;
        if (typeof navigator !== "undefined" && navigator.onLine === false) {
          setConnectionState("offline");
        } else if (attempt >= PROLONGED_DISCONNECT_ATTEMPTS) {
          setConnectionState("offline");
        } else {
          setConnectionState("reconnecting");
        }
      },
      onRoomEvent: (event) => {
        if (!cancelled) callbacksRef.current.onRoomEvent(event);
      },
      onClassSummary: (event) => {
        if (!cancelled) callbacksRef.current.onClassSummary(event);
      },
      onErrorEvent: (event) => {
        if (!cancelled) callbacksRef.current.onErrorEvent(event);
      },
    });

    clientRef.current = socket;
    socket.subscribeClass(classIdRef.current);
    socket.subscribeRooms(roomIdsRef.current);

    if (typeof navigator === "undefined" || navigator.onLine !== false) {
      setConnectionState("connecting");
      socket.activate();
    } else {
      setConnectionState("offline");
    }

    const handleOffline = () => {
      if (!cancelled) setConnectionState("offline");
    };

    const handleOnline = () => {
      if (cancelled) return;
      setConnectionState("reconnecting");
      socket.forceReconnectNow();
    };

    window.addEventListener("offline", handleOffline);
    window.addEventListener("online", handleOnline);

    return () => {
      cancelled = true;
      window.removeEventListener("offline", handleOffline);
      window.removeEventListener("online", handleOnline);
      socket.deactivate();
      if (clientRef.current === socket) {
        clientRef.current = null;
      }
    };
  }, [user?.userId]);

  useEffect(() => {
    clientRef.current?.subscribeClass(classId);
  }, [classId]);

  useEffect(() => {
    clientRef.current?.subscribeRooms(roomIdsRef.current);
  }, [roomIdsKey]);

  const sendMessage = useCallback(
    (roomId: string, request: WsSendMessageRequest): boolean => {
      return clientRef.current?.sendMessage(roomId, request) ?? false;
    },
    [],
  );

  return { connectionState, sendMessage };
}
