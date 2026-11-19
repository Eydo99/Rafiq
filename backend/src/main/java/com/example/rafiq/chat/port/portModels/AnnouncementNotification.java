package com.example.rafiq.chat.port.portModels;

import java.util.List;
import java.util.UUID;

public record AnnouncementNotification(
        UUID classId,
        UUID roomId,
        UUID messageId,
        UUID senderId,
        String title,
        String preview,
        List<UUID> recipientUserIds
) {
}
