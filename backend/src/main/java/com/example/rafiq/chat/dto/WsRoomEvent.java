package com.example.rafiq.chat.dto;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.UUID;

@Value
@Builder
public class WsRoomEvent {
    String eventType;
    UUID roomId;
    Instant timestamp;
    Object payload;
}