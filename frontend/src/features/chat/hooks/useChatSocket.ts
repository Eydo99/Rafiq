import { useCallback, useEffect, useRef, useState } from "react";
import { ChatSocketClient } from "../services/chatSocket";
import type { ChatAuth } from "../services/chatAuth";
import type {
  ConnectionState,
  WsClassSummaryEvent,
  WsErrorEvent,
  WsRoomEvent,
  WsSendMessageRequest,
} from "../types/chat.types";

const PROLONGED_DISCONNECT_ATTEMPTS = 4;

export interface UseChatSocketOptions {
  readonly auth: ChatAuth | null;
  readonly classId: string;
  readonly activeRoomId: string | null;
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
  auth,
  classId,
  activeRoomId,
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

  const activeRoomRef = useRef<string | null>(activeRoomId);
  activeRoomRef.current = activeRoomId;

  const classIdRef = useRef<string>(classId);
  classIdRef.current = classId;

  useEffect(() => {
    if (!auth?.token) {
      setConnectionState("offline");
      return;
    }

    let cancelled = false;

    const socket = new ChatSocketClient(auth.token, {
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
    socket.subscribeRoom(activeRoomRef.current);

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
  }, [auth?.token]);

  useEffect(() => {
    clientRef.current?.subscribeClass(classId);
  }, [classId]);

  useEffect(() => {
    clientRef.current?.subscribeRoom(activeRoomId);
  }, [activeRoomId]);

  const sendMessage = useCallback(
    (roomId: string, request: WsSendMessageRequest): boolean => {
      return clientRef.current?.sendMessage(roomId, request) ?? false;
    },
    [],
  );

  return { connectionState, sendMessage };
}
