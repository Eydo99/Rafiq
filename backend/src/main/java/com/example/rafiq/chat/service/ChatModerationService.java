package com.example.rafiq.chat.service;

import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.repository.ChatMessageRepository;
import com.example.rafiq.chat.repository.ChatModerationLogRepository;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.UUID;

@Service
public class ChatModerationService {

    public ChatModerationService(
            ChatRoomRepository roomRepository,
            ChatMessageRepository messageRepository,
            ChatModerationLogRepository moderationLogRepository,
            ClassMembershipChecker membershipChecker,
            SimpMessagingTemplate messagingTemplate,
            Clock clock) {}

    public void deleteMessage(
            UUID classId, UUID roomId, UUID messageId, UUID actorId, String reason) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public void undoDeleteMessage(UUID classId, UUID roomId, UUID messageId, UUID actorId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
