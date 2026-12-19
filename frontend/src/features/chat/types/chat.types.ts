/* DTOs matching the backend chat contract (com.example.rafiq.chat). */

export type ChatRoomType = "GENERAL" | "SUBJECT" | "ANNOUNCEMENTS";
export type ChatMessageKind = "TEXT" | "ANNOUNCEMENT" | "SYSTEM";
export type ChatMessageStatus =
  "VISIBLE" | "DELETED_BY_AUTHOR" | "REMOVED_BY_MODERATOR";
export type ChatRole = "LEADER" | "MODERATOR";
export type MuteDuration = "ONE_HOUR" | "ONE_DAY" | "INDEFINITE";

export interface ChatMuteRequest {
  readonly userId: string;
  readonly duration: MuteDuration;
  readonly reason?: string;
}

export interface ChatMuteResponse {
  readonly userId: string;
  readonly expiresAt: string | null;
  readonly reason: string | null;
}

export interface SendErrorBanner {
  readonly kind: "rate_limit" | "blocked_link" | "muted";
  readonly message: string;
  readonly persistent: boolean;
}

export interface ChatRoomLastMessage {
  readonly id: string;
  readonly content: string | null;
  readonly senderId: string;
  readonly senderUsername: string;
  readonly createdAt: string;
  readonly deleted: boolean;
  readonly hasAttachment?: boolean;
}

export interface ChatRoom {
  readonly id: string;
  readonly classId: string;
  readonly subjectId: string | null;
  readonly roomType: ChatRoomType;
  readonly isLocked: boolean;
  readonly unreadCount: number;
  readonly isMuted: boolean;
  readonly canPinAnnouncements?: boolean;
  readonly canPostAnnouncements?: boolean;
  readonly currentUserRole?: ChatRole | "MEMBER";
  readonly announcementMemberCount?: number | null;
  readonly createdAt: string;
  readonly lastMessage?: ChatRoomLastMessage | null;
}

export interface ChatReplyRef {
  readonly id: string;
  readonly authorName: string;
  readonly snippet: string;
}

export interface DeadlineAnnouncement {
  readonly announcementTitle: string;
  readonly subjectId: string;
  readonly deadline: string;
  readonly body: string;
}

export interface ChatAttachedItem {
  readonly id: string;
  readonly type: "SHEET" | "LAB" | "LECTURE";
  readonly title: string;
  readonly subject?: string;
  readonly deadline?: string;
  readonly problemCount?: number;
  readonly state?: "UPDATED" | "REMOVED" | null;
}

/**
 * The backend sends `userId`; the guide calls it `senderId`. Both are accepted
 * and normalised by `normalizeMessage`. Optional display fields are not sent by
 * the backend yet and stay undefined.
 */
export interface ChatMessage {
  readonly id: string;
  readonly roomId: string;
  readonly senderId: string;
  readonly senderUsername?: string;
  readonly senderName?: string;
  readonly senderRole?: ChatRole | "MEMBER" | null;
  readonly kind?: ChatMessageKind;
  readonly body: string;
  readonly status?: ChatMessageStatus;
  readonly deleted?: boolean;
  readonly replyTo?: ChatReplyRef | null;
  readonly replyToId?: string | null;
  readonly replyCount?: number;
  readonly attachedItem?: ChatAttachedItem | null;
  readonly pinnedAt?: string | null;
  readonly classItemId?: string | null;
  readonly createdAt: string;
}

export type LocalSendState = "sending" | "sent" | "failed";

export interface LocalMessage extends ChatMessage {
  readonly clientMessageId?: string;
  readonly localState?: LocalSendState;
  readonly failReason?: string;
}

export interface MessagePageResponse {
  readonly messages: ChatMessage[];
  readonly nextCursor: string | null;
  readonly hasMore: boolean;
}

export interface WsSendMessageRequest {
  readonly clientMessageId: string;
  readonly body: string;
  readonly replyToId?: string | null;
  readonly attachedItemId?: string | null;
}

export interface WsRoomEvent {
  readonly eventType:
    "MESSAGE_CREATED" | "MESSAGE_DELETED" | "MESSAGE_RESTORED" | string;
  readonly roomId: string;
  readonly timestamp?: string;
  readonly payload?: ChatMessage & { clientMessageId?: string };
  readonly messageId?: string;
  readonly status?: ChatMessageStatus;
  readonly deleted?: boolean;
  readonly body?: string;
  readonly content?: string | null;
  readonly hasAttachment?: boolean;
}

export interface WsClassSummaryEvent {
  readonly roomId: string;
  readonly messageId: string;
  readonly senderId: string;
  readonly senderUsername?: string;
  readonly preview: string;
  readonly hasAttachment?: boolean;
  readonly createdAt: string;
}

export interface WsErrorEvent {
  readonly code: string;
  readonly message: string;
  readonly clientMessageId?: string;
  readonly timestamp: string;
}

export type ConnectionState =
  "connecting" | "connected" | "reconnecting" | "offline";

/** Raw shape from the backend (`userId` instead of `senderId`). */
type RawMessage = Partial<ChatMessage> & {
  readonly id: string;
  readonly roomId: string;
  readonly userId?: string;
  readonly body?: string;
  readonly createdAt: string;
  readonly clientMessageId?: string;
};

export function normalizeMessage(raw: RawMessage): ChatMessage & {
  clientMessageId?: string;
} {
  const isDeleted = Boolean(
    raw.deleted ||
    raw.status === "DELETED_BY_AUTHOR" ||
    raw.status === "REMOVED_BY_MODERATOR",
  );
  return {
    ...raw,
    senderId: raw.senderId ?? raw.userId ?? "",
    senderUsername: raw.senderUsername ?? raw.senderName,
    body: isDeleted ? "" : (raw.body ?? ""),
    deleted: isDeleted,
    attachedItem: isDeleted ? null : raw.attachedItem,
  };
}
