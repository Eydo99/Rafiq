import { ENV_CONFIG } from "../../../config/env.config";
import { ApiNetworkError, HttpClient } from "../../../services/HttpClient";
import type {
  ChatMessage,
  ChatRoom,
  MessagePageResponse,
} from "../types/chat.types";
import { normalizeMessage } from "../types/chat.types";

const httpClient = new HttpClient(ENV_CONFIG.apiBaseUrl);

export class ChatUnauthorizedError extends Error {
  public readonly statusCode: 401 | 403;

  constructor(statusCode: 401 | 403, message = "Unauthorized") {
    super(message);
    this.name = "ChatUnauthorizedError";
    this.statusCode = statusCode;
    Object.setPrototypeOf(this, ChatUnauthorizedError.prototype);
  }
}

function rethrowAuthError(err: unknown): never {
  if (
    err instanceof ApiNetworkError &&
    (err.statusCode === 401 || err.statusCode === 403)
  ) {
    throw new ChatUnauthorizedError(err.statusCode, err.message);
  }
  throw err;
}

export interface ChatApiClient {
  getRooms(classId: string): Promise<ChatRoom[]>;
  getHistory(
    roomId: string,
    before?: string | null,
    limit?: number,
  ): Promise<MessagePageResponse>;
  getMessagesAfter(
    roomId: string,
    afterMessageId: string,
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
  async getRooms(classId: string): Promise<ChatRoom[]> {
    try {
      return await httpClient.get<ChatRoom[]>(
        `/classes/${encodeURIComponent(classId)}/chat/rooms`,
      );
    } catch (err: unknown) {
      rethrowAuthError(err);
    }
  },

  async getHistory(
    roomId: string,
    before?: string | null,
    limit = 50,
  ): Promise<MessagePageResponse> {
    const params = new URLSearchParams({ limit: String(limit) });
    if (before) {
      params.set("before", before);
    }
    try {
      const raw = await httpClient.get<RawMessagePageResponse>(
        `/chat/rooms/${encodeURIComponent(roomId)}/messages?${params.toString()}`,
      );
      return normalizePage(raw);
    } catch (err: unknown) {
      rethrowAuthError(err);
    }
  },

  async getMessagesAfter(
    roomId: string,
    afterMessageId: string,
    limit = 50,
  ): Promise<MessagePageResponse> {
    const params = new URLSearchParams({
      after: afterMessageId,
      limit: String(limit),
    });
    try {
      const raw = await httpClient.get<RawMessagePageResponse>(
        `/chat/rooms/${encodeURIComponent(roomId)}/messages?${params.toString()}`,
      );
      return normalizePage(raw);
    } catch (err: unknown) {
      rethrowAuthError(err);
    }
  },
};
