package com.example.rafiq.chat.dto;

import com.example.rafiq.chat.persistence.ChatMessageEntity;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class WsMessagePayload {
  UUID id;
  UUID roomId;
  UUID userId;
  String senderUsername;
  String kind;
  String body;
  UUID replyToId;
  UUID attachedItemId;
  UUID classItemId;
  String status;
  Instant createdAt;
  String clientMessageId;

  public static WsMessagePayload from(ChatMessageEntity entity, String clientMessageId) {
    return from(entity, clientMessageId, "Unknown User");
  }

  public static WsMessagePayload from(
      ChatMessageEntity entity, String clientMessageId, String senderUsername) {
    String resolvedUsername =
        senderUsername == null || senderUsername.isBlank() ? "Unknown User" : senderUsername;
    return WsMessagePayload.builder()
        .id(entity.getId())
        .roomId(entity.getRoomId())
        .userId(entity.getUserId())
        .senderUsername(resolvedUsername)
        .kind(entity.getKind().name())
        .body(entity.getBody())
        .replyToId(entity.getReplyToId())
        .attachedItemId(entity.getAttachedItemId())
        .classItemId(entity.getClassItemId())
        .status(entity.getStatus().name())
        .createdAt(entity.getCreatedAt())
        .clientMessageId(clientMessageId)
        .build();
  }
}
