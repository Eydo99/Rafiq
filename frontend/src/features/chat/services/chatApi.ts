import { ENV_CONFIG } from "../../../config/env.config";
import { AuthSessionService } from "../../../services/AuthSessionService";
import { ApiNetworkError, HttpClient } from "../../../services/HttpClient";
import type {
  ChatMessage,
  ChatMuteRequest,
  ChatMuteResponse,
  ChatRoom,
  DeadlineAnnouncement,
  MessagePageResponse,
} from "../types/chat.types";
import { normalizeMessage } from "../types/chat.types";

const httpClient = new HttpClient(ENV_CONFIG.apiBaseUrl);
const authSessionService = new AuthSessionService();
const apiBase = ENV_CONFIG.apiBaseUrl.replace(/\/+$/, "");

export class ChatUnauthorizedError extends Error {
  public readonly statusCode: 401 | 403;

  constructor(statusCode: 401 | 403, message = "Unauthorized") {
    super(message);
    this.name = "ChatUnauthorizedError";
    this.statusCode = statusCode;
    Object.setPrototypeOf(this, ChatUnauthorizedError.prototype);
  }
}

export class ChatConflictError extends Error {
  public readonly statusCode = 409;

  constructor(message = "Conflict") {
    super(message);
    this.name = "ChatConflictError";
    Object.setPrototypeOf(this, ChatConflictError.prototype);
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

async function requestWithCsrf<T>(
  method: "POST" | "DELETE",
  path: string,
  body?: object,
): Promise<T> {
  const csrf = await authSessionService.csrfHeaders().catch(() => ({}));
  const response = await fetch(`${apiBase}${path}`, {
    method,
    credentials: "include",
    headers: {
      Accept: "application/json",
      ...(body ? { "Content-Type": "application/json" } : {}),
      ...csrf,
    },
    body: body ? JSON.stringify(body) : undefined,
  });

  if (response.status === 401 || response.status === 403) {
    throw new ChatUnauthorizedError(response.status);
  }
  if (response.status === 409) {
    let msg = "Conflict";
    try {
      const data = (await response.json()) as { message?: string };
      if (data?.message) msg = data.message;
    } catch {
      /* ignore non-JSON body */
    }
    throw new ChatConflictError(msg);
  }
  if (!response.ok) {
    throw new ApiNetworkError(
      `HTTP request failed with status ${response.status}`,
      response.status,
      path,
    );
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

export interface ChatApiClient {
  getRooms(classId: string): Promise<ChatRoom[]>;
  getPinned(roomId: string): Promise<ChatMessage[]>;
  pinMessage(messageId: string): Promise<void>;
  unpinMessage(messageId: string): Promise<void>;
  sendDeadlineAnnouncement(
    roomId: string,
    announcement: DeadlineAnnouncement,
  ): Promise<ChatMessage>;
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
  deleteMessage(
    classId: string,
    roomId: string,
    messageId: string,
    reason?: string,
  ): Promise<void>;
  restoreMessage(
    classId: string,
    roomId: string,
    messageId: string,
  ): Promise<void>;
  muteUser(
    classId: string,
    request: ChatMuteRequest,
  ): Promise<ChatMuteResponse>;
  unmuteUser(classId: string, userId: string): Promise<void>;
  markRoomRead(roomId: string): Promise<void>;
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

  async getPinned(roomId) {
    try {
      const raw = await httpClient.get<
        Array<Parameters<typeof normalizeMessage>[0]>
      >(`/chat/rooms/${encodeURIComponent(roomId)}/pinned`);
      return raw.map(normalizeMessage);
    } catch (err: unknown) {
      rethrowAuthError(err);
    }
  },

  async sendDeadlineAnnouncement(roomId, announcement) {
    const raw = await requestWithCsrf<Parameters<typeof normalizeMessage>[0]>(
      "POST",
      `/chat/rooms/${encodeURIComponent(roomId)}/messages`,
      announcement,
    );
    return normalizeMessage(raw);
  },

  async pinMessage(messageId) {
    await requestWithCsrf(
      "POST",
      `/chat/messages/${encodeURIComponent(messageId)}/pin`,
    );
  },

  async unpinMessage(messageId) {
    await requestWithCsrf(
      "DELETE",
      `/chat/messages/${encodeURIComponent(messageId)}/pin`,
    );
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

  async deleteMessage(
    classId: string,
    roomId: string,
    messageId: string,
    reason?: string,
  ): Promise<void> {
    const query = reason ? `?reason=${encodeURIComponent(reason)}` : "";
    await requestWithCsrf<void>(
      "DELETE",
      `/classes/${encodeURIComponent(classId)}/chat/rooms/${encodeURIComponent(roomId)}/messages/${encodeURIComponent(messageId)}${query}`,
    );
  },

  async restoreMessage(
    classId: string,
    roomId: string,
    messageId: string,
  ): Promise<void> {
    await requestWithCsrf<void>(
      "POST",
      `/classes/${encodeURIComponent(classId)}/chat/rooms/${encodeURIComponent(roomId)}/messages/${encodeURIComponent(messageId)}/undo`,
    );
  },

  async muteUser(
    classId: string,
    request: ChatMuteRequest,
  ): Promise<ChatMuteResponse> {
    return requestWithCsrf<ChatMuteResponse>(
      "POST",
      `/classes/${encodeURIComponent(classId)}/chat/mutes`,
      request,
    );
  },

  async unmuteUser(classId: string, userId: string): Promise<void> {
    await requestWithCsrf<void>(
      "DELETE",
      `/classes/${encodeURIComponent(classId)}/chat/mutes/${encodeURIComponent(userId)}`,
    );
  },

  async markRoomRead(roomId: string): Promise<void> {
    await requestWithCsrf<unknown>(
      "POST",
      `/chat/rooms/${encodeURIComponent(roomId)}/read`,
    );
  },
};
