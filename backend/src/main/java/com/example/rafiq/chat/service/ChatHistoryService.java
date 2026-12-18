package com.example.rafiq.chat.service;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.chat.api.ChatMessageResponse;
import com.example.rafiq.chat.api.MessagePageResponse;
import com.example.rafiq.chat.enums.ChatMessageStatus;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.repository.ChatMessageRepository;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
@Slf4j
@Service
public class ChatHistoryService {

    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 50;

    private final ChatMessageRepository chatMessageRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final ClassMembershipChecker classMembershipChecker;
    private final CurrentUserProvider currentUserProvider;
    private final ApplicationUserRepository applicationUserRepository;

    public ChatHistoryService(
            ChatMessageRepository chatMessageRepository,
            ChatRoomRepository chatRoomRepository,
            ClassMembershipChecker classMembershipChecker,
            CurrentUserProvider currentUserProvider,
            ApplicationUserRepository applicationUserRepository) {
        this.chatMessageRepository = chatMessageRepository;
        this.chatRoomRepository = chatRoomRepository;
        this.classMembershipChecker = classMembershipChecker;
        this.currentUserProvider = currentUserProvider;
        this.applicationUserRepository = applicationUserRepository;
    }

    @Transactional(readOnly = true)
    public MessagePageResponse getHistory(UUID roomId, String before, Integer requestedLimit) {
        int limit = requestedLimit == null ? DEFAULT_PAGE_SIZE : requestedLimit;
        if (limit < 1 || limit > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Limit must be between 1 and 50");
        }

        ChatRoomEntity room = chatRoomRepository.findById(roomId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Chat room was not found"));

        UUID userId = currentUserProvider.getCurrentUserId();
        if (!classMembershipChecker.isMember(room.getClassId(), userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You must be a class member to read chat history");
        }

        List<ChatMessageEntity> fetchedMessages;
        if (before == null || before.isBlank()) {
            fetchedMessages = chatMessageRepository
                    .findByRoomIdAndStatusOrderByCreatedAtDescIdDesc(
                            roomId,
                            ChatMessageStatus.VISIBLE,
                            PageRequest.of(0, limit + 1));
        } else {
            MessageCursor cursor = decodeCursor(before);
            fetchedMessages = chatMessageRepository.findEarlierMessages(
                    roomId,
                    ChatMessageStatus.VISIBLE,
                    cursor.createdAt(),
                    cursor.messageId(),
                    PageRequest.of(0, limit + 1));
        }

        boolean hasMore = fetchedMessages.size() > limit;
        List<ChatMessageEntity> page = new ArrayList<>(
                fetchedMessages.subList(0, Math.min(limit, fetchedMessages.size())));

        // Queries return newest-first; clients display each page oldest-first.
        Collections.reverse(page);

        String nextCursor = hasMore && !page.isEmpty()
                ? encodeCursor(page.getFirst())
                : null;

        List<ChatMessageResponse> responses = mapWithUsernames(room.getClassId(), page);
        return new MessagePageResponse(responses, nextCursor, hasMore);
    }

    private String encodeCursor(ChatMessageEntity message) {
        String cursorValue = message.getCreatedAt() + "|" + message.getId();
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(cursorValue.getBytes(StandardCharsets.UTF_8));
    }

    private MessageCursor decodeCursor(String encodedCursor) {
        try {
            String cursorValue = new String(
                    Base64.getUrlDecoder().decode(encodedCursor), StandardCharsets.UTF_8);
            int separator = cursorValue.lastIndexOf('|');
            if (separator <= 0 || separator == cursorValue.length() - 1) {
                throw new IllegalArgumentException("Cursor must contain a timestamp and message ID");
            }

            Instant createdAt = Instant.parse(cursorValue.substring(0, separator));
            UUID messageId = UUID.fromString(cursorValue.substring(separator + 1));
            return new MessageCursor(createdAt, messageId);
        } catch (IllegalArgumentException | DateTimeParseException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid message cursor", exception);
        }
    }

    private record MessageCursor(Instant createdAt, UUID messageId) {}

    public MessagePageResponse getMessagesAfter(UUID roomId, UUID afterMessageId, Integer requestedLimit) {
        ChatRoomEntity room = chatRoomRepository.findById(roomId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Chat room was not found"));

        UUID userId = currentUserProvider.getCurrentUserId();
        if (!classMembershipChecker.isMember(room.getClassId(), userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You must be a class member to view messages");
        }

        ChatMessageEntity anchor = chatMessageRepository.findByIdAndRoomId(afterMessageId, roomId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Anchor message was not found in this room"));

        int limit = (requestedLimit == null)
                ? 50
                : Math.min(Math.max(requestedLimit, 1), 50);

        // Fetch limit + 1 to detect if more messages exist (Scenario 7.6)
        List<ChatMessageEntity> fetched = chatMessageRepository.findVisibleMessagesAfter(
                roomId,
                anchor.getCreatedAt(),
                anchor.getId(),
                PageRequest.of(0, limit + 1)
        );

        boolean hasMore = fetched.size() > limit;
        List<ChatMessageEntity> page = hasMore ? fetched.subList(0, limit) : fetched;

        List<ChatMessageResponse> responses = mapWithUsernames(room.getClassId(), page);

        String nextCursor = hasMore && !responses.isEmpty()
                ? responses.get(responses.size() - 1).id().toString()
                : null;

        return new MessagePageResponse(responses, nextCursor, hasMore);
    }

    private List<ChatMessageResponse> mapWithUsernames(
            UUID classId, List<ChatMessageEntity> messages) {
        if (messages.isEmpty()) {
            return List.of();
        }
        Set<UUID> userIds = messages.stream()
                .map(ChatMessageEntity::getUserId)
                .collect(Collectors.toSet());
        Map<UUID, String> usernamesById = applicationUserRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(
                        ApplicationUserEntity::getId,
                        ApplicationUserEntity::getUsername,
                        (a, b) -> a));
        Map<UUID, ClassRole> rolesById = userIds.stream()
                .collect(Collectors.toMap(
                        uid -> uid,
                        uid -> classMembershipChecker.getRole(classId, uid).orElse(ClassRole.MEMBER)));
        return messages.stream()
                .map(msg -> ChatMessageResponse.from(
                        msg,
                        usernamesById.getOrDefault(msg.getUserId(), ChatMessageResponse.UNKNOWN_USER),
                        rolesById.getOrDefault(msg.getUserId(), ClassRole.MEMBER)))
                .toList();
    }
}
