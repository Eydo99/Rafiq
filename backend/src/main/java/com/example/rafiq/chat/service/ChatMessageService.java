package com.example.rafiq.chat.service;

import com.example.rafiq.chat.enums.ChatMessageKind;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.repository.ChatMessageRepository;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class ChatMessageService {

    public static final int MAX_MESSAGE_LENGTH = 2000;

    private final ChatMessageRepository chatMessageRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final ClassMembershipChecker classMembershipChecker;
    private final CurrentUserProvider currentUserProvider;
    private final ChatMuteService chatMuteService;
    private final ChatRateLimitService chatRateLimitService;
    private final ChatLinkFilterService chatLinkFilterService;

    public ChatMessageService(
            ChatMessageRepository chatMessageRepository,
            ChatRoomRepository chatRoomRepository,
            ClassMembershipChecker classMembershipChecker,
            CurrentUserProvider currentUserProvider,
            ChatMuteService chatMuteService,
            ChatRateLimitService chatRateLimitService,
            ChatLinkFilterService chatLinkFilterService) {
        this.chatMessageRepository = chatMessageRepository;
        this.chatRoomRepository = chatRoomRepository;
        this.classMembershipChecker = classMembershipChecker;
        this.currentUserProvider = currentUserProvider;
        this.chatMuteService = chatMuteService;
        this.chatRateLimitService = chatRateLimitService;
        this.chatLinkFilterService = chatLinkFilterService;
    }

    @Transactional
    public ChatMessageEntity sendTextMessage(UUID roomId, String body) {
        return sendTextMessage(roomId, currentUserProvider.getCurrentUserId(), body);
    }

    
    @Transactional
    public ChatMessageEntity sendTextMessage(UUID roomId, UUID userId, String body) {
        if (roomId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Room ID is required");
        }
        validateBody(body);

        ChatRoomEntity room = chatRoomRepository.findById(roomId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Chat room was not found"));

        if (!classMembershipChecker.isMember(room.getClassId(), userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You must be a class member to send messages");
        }

        if (chatMuteService.isUserMuted(room.getClassId(), userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You are muted in this class");
        }

        chatRateLimitService.checkRateLimit(userId);
        chatLinkFilterService.validateMessageContent(body);

        // Only check role when the room is locked (Scenario 12.5; full lock endpoints built in M3)
        if (room.isLocked()) {
            var role = classMembershipChecker.getRole(room.getClassId(), userId)
                    .orElse(ClassRole.MEMBER);
            if (role == ClassRole.MEMBER) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "This room is locked");
            }
        }

        ChatMessageEntity message = new ChatMessageEntity(
                room.getId(), userId, ChatMessageKind.TEXT, body, null, null);
        return chatMessageRepository.save(message);
    }

    private void validateBody(String body) {
        if (body == null || body.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message cannot be empty");
        }

        int characterCount = body.codePointCount(0, body.length());
        if (characterCount > MAX_MESSAGE_LENGTH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message cannot exceed limit");
        }
    }
}
