package com.example.rafiq.chat.api;

import com.example.rafiq.chat.enums.ChatMessageKind;
import com.example.rafiq.chat.enums.ChatMessageStatus;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import java.time.Instant;
import java.util.UUID;

public record ChatMessageResponse(
    UUID id,
    UUID roomId,
    UUID userId,
    String senderUsername,
    ClassRole senderRole,
    ChatMessageKind kind,
    String body,
    UUID replyToId,
    UUID attachedItemId,
    UUID classItemId,
    ChatMessageStatus status,
    Instant pinnedAt,
    UUID pinnedBy,
    Instant createdAt) {

  public static final String UNKNOWN_USER = "Unknown User";

  public static ChatMessageResponse from(ChatMessageEntity message) {
    return from(message, UNKNOWN_USER, ClassRole.MEMBER);
  }

  public static ChatMessageResponse from(ChatMessageEntity message, String senderUsername) {
    return from(message, senderUsername, ClassRole.MEMBER);
  }

  public static ChatMessageResponse from(
      ChatMessageEntity message, String senderUsername, ClassRole senderRole) {
    String maskedBody = message.getStatus() == ChatMessageStatus.VISIBLE ? message.getBody() : "";
    String resolvedUsername =
        senderUsername == null || senderUsername.isBlank() ? UNKNOWN_USER : senderUsername;
    ClassRole resolvedRole = senderRole != null ? senderRole : ClassRole.MEMBER;
    return new ChatMessageResponse(
        message.getId(),
        message.getRoomId(),
        message.getUserId(),
        resolvedUsername,
        resolvedRole,
        message.getKind(),
        maskedBody,
        message.getReplyToId(),
        message.getAttachedItemId(),
        message.getClassItemId(),
        message.getStatus(),
        message.getPinnedAt(),
        message.getPinnedBy(),
        message.getCreatedAt());
  }
}
