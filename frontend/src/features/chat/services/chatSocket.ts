import { Client, type IMessage, type StompSubscription } from "@stomp/stompjs";
import { ENV_CONFIG } from "../../../config/env.config";
import type {
  WsClassSummaryEvent,
  WsErrorEvent,
  WsRoomEvent,
  WsSendMessageRequest,
} from "../types/chat.types";
import { normalizeMessage } from "../types/chat.types";

const BACKOFF_STEPS_MS = [1000, 2000, 4000, 8000, 16000, 30000] as const;

/**
 * Derive raw WebSocket URL (`/ws/chat`, no SockJS) from `ENV_CONFIG.apiBaseUrl`.
 * The browser automatically sends the `JSESSIONID` cookie on the handshake.
 */
export function resolveChatWsUrl(
  apiBaseUrl: string = ENV_CONFIG.apiBaseUrl,
): string {
  if (/^https?:\/\//i.test(apiBaseUrl)) {
    const parsed = new URL(apiBaseUrl);
    const protocol = parsed.protocol === "https:" ? "wss:" : "ws:";
    return `${protocol}//${parsed.host}/ws/chat`;
  }
  if (typeof window !== "undefined" && window.location) {
    const isLocalDev =
      window.location.hostname === "localhost" &&
      (window.location.port === "3000" || window.location.port === "4200");
    if (isLocalDev) {
      return "ws://localhost:8080/ws/chat";
    }
    const protocol = window.location.protocol === "https:" ? "wss:" : "ws:";
    return `${protocol}//${window.location.host}/ws/chat`;
  }
  return "ws://localhost:8080/ws/chat";
}

export interface ChatSocketHandlers {
  onConnect: (isReconnect: boolean) => void;
  onDisconnect: (attempt: number) => void;
  onRoomEvent: (event: WsRoomEvent) => void;
  onClassSummary: (event: WsClassSummaryEvent) => void;
  onErrorEvent: (event: WsErrorEvent) => void;
}

export class ChatSocketClient {
  private readonly client: Client;
  private readonly handlers: ChatSocketHandlers;
  private hasConnectedOnce = false;
  private reconnectAttempt = 0;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private disposed = false;

  private subscribedRoomIds = new Set<string>();
  private currentClassId: string | null = null;
  private roomSubs = new Map<string, StompSubscription>();
  private summarySub: StompSubscription | null = null;
  private errorSub: StompSubscription | null = null;

  constructor(handlers: ChatSocketHandlers) {
    this.handlers = handlers;

    this.client = new Client({
      brokerURL: resolveChatWsUrl(),
      connectHeaders: {},
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      // Manage exponential backoff manually: 1s -> 2s -> 4s -> 8s -> 16s -> 30s
      reconnectDelay: 0,
      onConnect: () => {
        if (this.disposed) return;
        const isReconnect = this.hasConnectedOnce;
        this.hasConnectedOnce = true;
        this.reconnectAttempt = 0;
        this.clearReconnectTimer();
        this.resubscribeAll();
        this.handlers.onConnect(isReconnect);
      },
      onWebSocketClose: () => {
        if (this.disposed) return;
        this.clearSubscriptionRefs();
        this.scheduleReconnect();
      },
      onStompError: () => {
        if (this.disposed) return;
        this.clearSubscriptionRefs();
        this.scheduleReconnect();
      },
    });
  }

  public activate(): void {
    if (this.disposed) return;
    this.client.activate();
  }

  public deactivate(): void {
    this.disposed = true;
    this.clearReconnectTimer();
    this.unsubscribeAllRooms();
    this.summarySub?.unsubscribe();
    this.errorSub?.unsubscribe();
    this.clearSubscriptionRefs();
    void this.client.deactivate();
  }

  public isConnected(): boolean {
    return this.client.connected;
  }

  public subscribeClass(classId: string): void {
    if (this.currentClassId === classId && this.summarySub) return;
    this.summarySub?.unsubscribe();
    this.summarySub = null;
    this.currentClassId = classId;
    if (this.client.connected) {
      this.doSubscribeClass(classId);
    }
  }

  public subscribeRoom(roomId: string | null): void {
    this.subscribeRooms(roomId ? [roomId] : []);
  }

  public subscribeRooms(roomIds: ReadonlyArray<string>): void {
    const nextIds = new Set(roomIds.filter(Boolean));

    for (const [existingId, sub] of this.roomSubs.entries()) {
      if (!nextIds.has(existingId)) {
        try {
          sub.unsubscribe();
        } catch {
          /* ignore if socket already closed */
        }
        this.roomSubs.delete(existingId);
      }
    }

    this.subscribedRoomIds = nextIds;

    if (this.client.connected) {
      for (const roomId of nextIds) {
        if (!this.roomSubs.has(roomId)) {
          this.doSubscribeRoom(roomId);
        }
      }
    }
  }

  public sendMessage(roomId: string, request: WsSendMessageRequest): boolean {
    if (!this.client.connected) {
      return false;
    }
    this.client.publish({
      destination: `/app/rooms/${roomId}/send`,
      body: JSON.stringify(request),
    });
    return true;
  }

  public forceReconnectNow(): void {
    if (this.disposed || this.client.connected) return;
    this.clearReconnectTimer();
    this.reconnectAttempt = 0;
    this.client.activate();
  }

  private unsubscribeAllRooms(): void {
    for (const sub of this.roomSubs.values()) {
      try {
        sub.unsubscribe();
      } catch {
        /* ignore if socket already closed */
      }
    }
    this.roomSubs.clear();
  }

  private clearSubscriptionRefs(): void {
    this.roomSubs.clear();
    this.summarySub = null;
    this.errorSub = null;
  }

  private resubscribeAll(): void {
    this.errorSub = this.client.subscribe(
      "/user/queue/errors",
      (frame: IMessage) => {
        try {
          const event = JSON.parse(frame.body) as WsErrorEvent;
          this.handlers.onErrorEvent(event);
        } catch {
          /* ignore malformed frame */
        }
      },
    );

    if (this.currentClassId) {
      this.doSubscribeClass(this.currentClassId);
    }
    for (const roomId of this.subscribedRoomIds) {
      this.doSubscribeRoom(roomId);
    }
  }

  private doSubscribeClass(classId: string): void {
    this.summarySub = this.client.subscribe(
      `/topic/classes/${classId}/summary`,
      (frame: IMessage) => {
        try {
          const event = JSON.parse(frame.body) as WsClassSummaryEvent;
          this.handlers.onClassSummary(event);
        } catch {
          /* ignore malformed frame */
        }
      },
    );
  }

  private doSubscribeRoom(roomId: string): void {
    const sub = this.client.subscribe(
      `/topic/rooms/${roomId}`,
      (frame: IMessage) => {
        try {
          const raw = JSON.parse(frame.body) as WsRoomEvent & {
            type?: string;
          };
          const eventType = raw.eventType ?? raw.type ?? "";
          const payload = raw.payload
            ? normalizeMessage(raw.payload)
            : undefined;
          this.handlers.onRoomEvent({
            ...raw,
            eventType,
            roomId: raw.roomId ?? roomId,
            payload,
          });
        } catch {
          /* ignore malformed frame */
        }
      },
    );
    this.roomSubs.set(roomId, sub);
  }

  private scheduleReconnect(): void {
    if (this.disposed) return;
    this.reconnectAttempt += 1;
    this.handlers.onDisconnect(this.reconnectAttempt);

    if (typeof navigator !== "undefined" && navigator.onLine === false) {
      return;
    }

    const delay =
      BACKOFF_STEPS_MS[
        Math.min(this.reconnectAttempt - 1, BACKOFF_STEPS_MS.length - 1)
      ];

    this.clearReconnectTimer();
    this.reconnectTimer = setTimeout(() => {
      if (!this.disposed && !this.client.connected) {
        this.client.activate();
      }
    }, delay);
  }

  private clearReconnectTimer(): void {
    if (this.reconnectTimer !== null) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
  }
}
