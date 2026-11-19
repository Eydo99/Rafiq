package com.example.rafiq.chat.api;

import com.example.rafiq.chat.enums.ChatMessageKind;
import com.example.rafiq.chat.enums.ChatMessageStatus;
import com.example.rafiq.chat.persistence.ChatMessageEntity;

import java.time.Instant;
import java.util.UUID;

public record ChatMessageResponse(
        UUID id,
        UUID roomId,
        UUID userId,
        ChatMessageKind kind,
        String body,
        UUID replyToId,
        UUID attachedItemId,
        UUID classItemId,
        ChatMessageStatus status,
        Instant pinnedAt,
        UUID pinnedBy,
        Instant createdAt) {

    public static ChatMessageResponse from(ChatMessageEntity message) {
        return new ChatMessageResponse(
                message.getId(),
                message.getRoomId(),
                message.getUserId(),
                message.getKind(),
                message.getBody(),
                message.getReplyToId(),
                message.getAttachedItemId(),
                message.getClassItemId(),
                message.getStatus(),
                message.getPinnedAt(),
                message.getPinnedBy(),
                message.getCreatedAt());
    }
}
