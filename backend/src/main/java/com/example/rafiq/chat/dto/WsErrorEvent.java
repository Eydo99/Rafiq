package com.example.rafiq.chat.dto;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;

@Value
@Builder
public class WsErrorEvent {
    String code;
    String message;
    String clientMessageId;
    Instant timestamp;
}