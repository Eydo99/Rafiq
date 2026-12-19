import type { ClassCardDto } from "../../models/interfaces/classes.dto";
import type { ChatUser } from "./services/chatAuth";
import type { ChatRoom, LocalMessage } from "./types/chat.types";

const MAX_CACHED_MESSAGES_PER_ROOM = 100;

export const roomsByClassId = new Map<string, ChatRoom[]>();
export const messagesByRoomId = new Map<string, LocalMessage[]>();
export const lastSelectedRoomIdByClassId = new Map<string, string>();

let cachedClasses: ReadonlyArray<ClassCardDto> | null = null;
let lastSelectedClassId: string | null = null;
let cachedChatUser: ChatUser | null = null;
let activeCacheUserId: string | null = null;

export function ensureChatCacheUser(userId: string | null): void {
  if (userId && activeCacheUserId && activeCacheUserId !== userId) {
    clearChatCache();
  }
  if (userId) {
    activeCacheUserId = userId;
  }
}

export function getCachedChatUser(): ChatUser | null {
  return cachedChatUser;
}

export function setCachedChatUser(user: ChatUser | null): void {
  if (user && activeCacheUserId && activeCacheUserId !== user.userId) {
    clearChatCache();
  }
  cachedChatUser = user;
  if (user) {
    activeCacheUserId = user.userId;
  }
}

export function getCachedClasses(): ReadonlyArray<ClassCardDto> | null {
  return cachedClasses;
}

export function setCachedClasses(classes: ReadonlyArray<ClassCardDto>): void {
  cachedClasses = classes;
}

export function getLastSelectedClassId(): string | null {
  return lastSelectedClassId;
}

export function setLastSelectedClassId(classId: string | null): void {
  lastSelectedClassId = classId;
}

export function getLastSelectedRoomId(classId: string): string | null {
  return lastSelectedRoomIdByClassId.get(classId) ?? null;
}

export function setLastSelectedRoomId(classId: string, roomId: string): void {
  if (!classId || !roomId) return;
  lastSelectedRoomIdByClassId.set(classId, roomId);
}

export function getCachedRooms(classId: string): ChatRoom[] | undefined {
  return roomsByClassId.get(classId);
}

export function setCachedRooms(classId: string, rooms: ChatRoom[]): void {
  if (!classId) return;
  roomsByClassId.set(classId, rooms);
}

export function getCachedMessages(roomId: string): LocalMessage[] | undefined {
  return messagesByRoomId.get(roomId);
}

export function setCachedMessages(
  roomId: string,
  messages: LocalMessage[],
): void {
  if (!roomId) return;
  const trimmed =
    messages.length > MAX_CACHED_MESSAGES_PER_ROOM
      ? messages.slice(-MAX_CACHED_MESSAGES_PER_ROOM)
      : messages;
  messagesByRoomId.set(roomId, trimmed);
}

export function clearChatCache(): void {
  roomsByClassId.clear();
  messagesByRoomId.clear();
  lastSelectedRoomIdByClassId.clear();
  cachedClasses = null;
  lastSelectedClassId = null;
  cachedChatUser = null;
  activeCacheUserId = null;
}
