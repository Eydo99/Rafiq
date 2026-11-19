package com.example.rafiq.chat.port.portModels;

import com.example.rafiq.chat.enums.VaultItemStatus;

import java.time.Instant;
import java.util.UUID;

public record VaultItemSummary(
        UUID id,
        UUID classId,
        String type,
        String title,
        String subjectName,
        Instant deadline,
        Integer pageCount,
        VaultItemStatus status
) {
}
