import { ENV_CONFIG } from "../../../config/env.config";
import { HttpClient } from "../../../services/HttpClient";
import type {
  ChatMessage,
  ChatRoom,
  MessagePageResponse,
} from "../types/chat.types";
import { normalizeMessage } from "../types/chat.types";
import type { ChatAuth } from "./chatAuth";
import { authHeaders } from "./chatAuth";

const httpClient = new HttpClient(ENV_CONFIG.apiBaseUrl);

// TODO: replace with GET /api/v1/classes/{classId}/chat/rooms once the backend endpoint exists
// (Backend endpoint exists; this fallback is only used if a 404 is returned.)
function buildFallbackRooms(classId: string): ChatRoom[] {
  const now = new Date().toISOString();
  return [
    {
      id: "stub-announcements",
      classId,
      subjectId: null,
      roomType: "ANNOUNCEMENTS",
      isLocked: false,
      unreadCount: 0,
      isMuted: false,
      createdAt: now,
    },
    {
      id: "stub-general",
      classId,
      subjectId: null,
      roomType: "GENERAL",
      isLocked: false,
      unreadCount: 0,
      isMuted: false,
      createdAt: now,
    },
    {
      id: "stub-databases",
      classId,
      subjectId: "bbbb0003-0000-0000-0000-000000000003",
      roomType: "SUBJECT",
      isLocked: false,
      unreadCount: 0,
      isMuted: false,
      createdAt: now,
    },
    {
      id: "stub-algorithms",
      classId,
      subjectId: "bbbb0001-0000-0000-0000-000000000001",
      roomType: "SUBJECT",
      isLocked: false,
      unreadCount: 0,
      isMuted: false,
      createdAt: now,
    },
  ];
}

export interface ChatApiClient {
  getRooms(classId: string, auth: ChatAuth | null): Promise<ChatRoom[]>;
  getHistory(
    roomId: string,
    auth: ChatAuth | null,
    before?: string | null,
    limit?: number,
  ): Promise<MessagePageResponse>;
  getMessagesAfter(
    roomId: string,
    afterMessageId: string,
    auth: ChatAuth | null,
    limit?: number,
  ): Promise<MessagePageResponse>;
}

interface RawMessagePageResponse {
  readonly messages: Array<Parameters<typeof normalizeMessage>[0]>;
  readonly nextCursor: string | null;
  readonly hasMore: boolean;
}

function normalizePage(raw: RawMessagePageResponse): MessagePageResponse {
  return {
    messages: (raw.messages ?? []).map(
      (m) => normalizeMessage(m) as ChatMessage,
    ),
    nextCursor: raw.nextCursor ?? null,
    hasMore: Boolean(raw.hasMore),
  };
}

export const chatApi: ChatApiClient = {
  async getRooms(classId: string, auth: ChatAuth | null): Promise<ChatRoom[]> {
    try {
      return await httpClient.get<ChatRoom[]>(
        `/classes/${encodeURIComponent(classId)}/chat/rooms`,
        authHeaders(auth),
      );
    } catch (err: unknown) {
      if (
        typeof err === "object" &&
        err !== null &&
        "statusCode" in err &&
        (err as { statusCode: number }).statusCode === 404
      ) {
        return buildFallbackRooms(classId);
      }
      throw err;
    }
  },

  async getHistory(
    roomId: string,
    auth: ChatAuth | null,
    before?: string | null,
    limit = 50,
  ): Promise<MessagePageResponse> {
    const params = new URLSearchParams({ limit: String(limit) });
    if (before) {
      params.set("before", before);
    }
    const raw = await httpClient.get<RawMessagePageResponse>(
      `/chat/rooms/${encodeURIComponent(roomId)}/messages?${params.toString()}`,
      authHeaders(auth),
    );
    return normalizePage(raw);
  },

  async getMessagesAfter(
    roomId: string,
    afterMessageId: string,
    auth: ChatAuth | null,
    limit = 50,
  ): Promise<MessagePageResponse> {
    const params = new URLSearchParams({
      after: afterMessageId,
      limit: String(limit),
    });
    const raw = await httpClient.get<RawMessagePageResponse>(
      `/chat/rooms/${encodeURIComponent(roomId)}/messages?${params.toString()}`,
      authHeaders(auth),
    );
    return normalizePage(raw);
  },
};
