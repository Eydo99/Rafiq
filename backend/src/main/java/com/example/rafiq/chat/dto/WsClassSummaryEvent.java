package com.example.rafiq.chat.dto;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.UUID;

@Value
@Builder
public class WsClassSummaryEvent {
    UUID roomId;
    UUID messageId;
    UUID senderId;
    String senderUsername;
    String preview;
    boolean hasAttachment;
    Instant createdAt;
}