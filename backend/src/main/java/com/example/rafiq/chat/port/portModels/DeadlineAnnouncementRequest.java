package com.example.rafiq.chat.port.portModels;

import java.time.Instant;
import java.util.UUID;

public record DeadlineAnnouncementRequest(
        UUID classId,
        UUID subjectId,
        UUID authorId,
        String title,
        String body,
        Instant deadline) {
}
