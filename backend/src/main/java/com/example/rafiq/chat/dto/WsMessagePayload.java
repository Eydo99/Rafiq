package com.example.rafiq.chat.dto;

import com.example.rafiq.chat.persistence.ChatMessageEntity;
import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.UUID;

@Value
@Builder
public class WsMessagePayload {
    UUID id;
    UUID roomId;
    UUID userId;
    String kind;
    String body;
    UUID replyToId;
    UUID attachedItemId;
    String status;
    Instant createdAt;
    String clientMessageId;

    public static WsMessagePayload from(ChatMessageEntity entity, String clientMessageId) {
        return WsMessagePayload.builder()
                .id(entity.getId())
                .roomId(entity.getRoomId())
                .userId(entity.getUserId())
                .kind(entity.getKind().name())
                .body(entity.getBody())
                .replyToId(entity.getReplyToId())
                .attachedItemId(entity.getAttachedItemId())
                .status(entity.getStatus().name())
                .createdAt(entity.getCreatedAt())
                .clientMessageId(clientMessageId)
                .build();
    }
}