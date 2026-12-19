package com.example.rafiq.chat.service;

import com.example.rafiq.chat.enums.ChatModerationAction;
import com.example.rafiq.chat.persistence.ChatModerationLog;
import com.example.rafiq.chat.repository.ChatModerationLogRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ChatAuditLogService {

    private final ChatModerationLogRepository moderationLogRepository;

    public ChatAuditLogService(ChatModerationLogRepository moderationLogRepository) {
        this.moderationLogRepository = moderationLogRepository;
    }

    public void log(
            UUID classId,
            UUID roomId,
            UUID messageId,
            UUID actorId,
            UUID targetUserId,
            ChatModerationAction action,
            String reason) {
        ChatModerationLog entry = new ChatModerationLog();
        entry.setClassId(classId);
        entry.setRoomId(roomId);
        entry.setMessageId(messageId);
        entry.setActorId(actorId);
        entry.setTargetUserId(targetUserId);
        entry.setAction(action);
        entry.setReason(reason);
        moderationLogRepository.save(entry);
    }
}
