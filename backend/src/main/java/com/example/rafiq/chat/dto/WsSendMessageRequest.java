package com.example.rafiq.chat.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WsSendMessageRequest {
    private String clientMessageId; // Echoed back so UI flips "Sending" -> "Sent"
    private String body;
    private UUID replyToId;
    private UUID attachedItemId;
}