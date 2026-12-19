package com.example.rafiq.chat.service;

import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.chat.api.MessagePageResponse;
import com.example.rafiq.chat.enums.ChatMessageKind;
import com.example.rafiq.chat.enums.ChatMessageStatus;
import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.repository.ChatMessageRepository;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class ChatHistoryServiceTest {

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @Mock
    private ChatRoomRepository chatRoomRepository;

    @Mock
    private ClassMembershipChecker classMembershipChecker;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private ApplicationUserRepository applicationUserRepository;

    @InjectMocks
    private ChatHistoryService chatHistoryService;

    @Test
    void loadsLatestPageInDisplayOrderAndReturnsCursorWhenOlderMessagesExist() {
        UUID roomId = UUID.randomUUID();
        UUID classId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(
                new ChatRoomEntity(classId, null, ChatRoomType.GENERAL)));
        when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
        when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);

        Instant olderTime = Instant.parse("2026-11-19T10:00:00Z");
        Instant newerTime = Instant.parse("2026-11-19T10:01:00Z");
        UUID olderId = UUID.randomUUID();
        UUID newerId = UUID.randomUUID();
        ChatMessageEntity older = message(olderId, roomId, userId, olderTime, "older");
        ChatMessageEntity newer = message(newerId, roomId, userId, newerTime, "newer");
        ChatMessageEntity extraOlder = mock(ChatMessageEntity.class);
        when(chatMessageRepository.findByRoomIdOrderByCreatedAtDescIdDesc(
                roomId, PageRequest.of(0, 3)))
                .thenReturn(List.of(newer, older, extraOlder));

        MessagePageResponse response = chatHistoryService.getHistory(roomId, null, 2);

        assertEquals(List.of("older", "newer"), response.messages().stream()
                .map(message -> message.body())
                .toList());
        assertTrue(response.hasMore());
        assertEquals(olderTime + "|" + olderId, decode(response.nextCursor()));
        verify(chatMessageRepository).findByRoomIdOrderByCreatedAtDescIdDesc(
                roomId, PageRequest.of(0, 3));
    }

    @Test
    void usesDefaultPageSizeAndReturnsNullCursorWhenAtRoomStart() {
        UUID roomId = UUID.randomUUID();
        UUID classId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(
                new ChatRoomEntity(classId, null, ChatRoomType.GENERAL)));
        when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
        when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
        when(chatMessageRepository.findByRoomIdOrderByCreatedAtDescIdDesc(
                roomId, PageRequest.of(0, 51)))
                .thenReturn(List.of());

        MessagePageResponse response = chatHistoryService.getHistory(roomId, null, null);

        assertTrue(response.messages().isEmpty());
        assertFalse(response.hasMore());
        assertNull(response.nextCursor());
    }

    @Test
    void loadsMessagesOlderThanDecodedCursor() {
        UUID roomId = UUID.randomUUID();
        UUID classId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant cursorTime = Instant.parse("2026-11-19T10:05:00Z");
        UUID cursorId = UUID.randomUUID();
        String cursor = encode(cursorTime + "|" + cursorId);
        when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(
                new ChatRoomEntity(classId, null, ChatRoomType.GENERAL)));
        when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
        when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
        when(chatMessageRepository.findEarlierMessagesByRoomId(
                roomId,
                cursorTime,
                cursorId,
                PageRequest.of(0, 6)))
                .thenReturn(List.of());

        MessagePageResponse response = chatHistoryService.getHistory(roomId, cursor, 5);

        assertTrue(response.messages().isEmpty());
        assertFalse(response.hasMore());
        assertNull(response.nextCursor());
        verify(chatMessageRepository).findEarlierMessagesByRoomId(
                roomId,
                cursorTime,
                cursorId,
                PageRequest.of(0, 6));
    }

    @Test
    void includesSoftDeletedMessagesWithSanitizedBodyAndClearedAttachments() {
        UUID roomId = UUID.randomUUID();
        UUID classId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(
                new ChatRoomEntity(classId, null, ChatRoomType.GENERAL)));
        when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
        when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);

        UUID deletedId = UUID.randomUUID();
        ChatMessageEntity deletedMsg = mock(ChatMessageEntity.class);
        when(deletedMsg.getId()).thenReturn(deletedId);
        when(deletedMsg.getRoomId()).thenReturn(roomId);
        when(deletedMsg.getUserId()).thenReturn(userId);
        when(deletedMsg.getKind()).thenReturn(ChatMessageKind.TEXT);
        when(deletedMsg.getStatus()).thenReturn(ChatMessageStatus.DELETED_BY_AUTHOR);
        when(deletedMsg.getCreatedAt()).thenReturn(Instant.parse("2026-11-19T10:02:00Z"));

        when(chatMessageRepository.findByRoomIdOrderByCreatedAtDescIdDesc(
                roomId, PageRequest.of(0, 51)))
                .thenReturn(List.of(deletedMsg));

        MessagePageResponse response = chatHistoryService.getHistory(roomId, null, 50);

        assertEquals(1, response.messages().size());
        var dto = response.messages().getFirst();
        assertEquals(deletedId, dto.id());
        assertTrue(dto.deleted());
        assertEquals("", dto.body());
        assertNull(dto.attachedItemId());
        assertNull(dto.classItemId());
        assertNull(dto.pinnedAt());
        assertNull(dto.pinnedBy());
    }

    @Test
    void rejectsInvalidCursor() {
        UUID roomId = UUID.randomUUID();
        UUID classId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(
                new ChatRoomEntity(classId, null, ChatRoomType.GENERAL)));
        when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
        when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatHistoryService.getHistory(roomId, "not-a-cursor", 50));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(chatMessageRepository);
    }

    @Test
    void rejectsLimitOutsideDocumentedRange() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatHistoryService.getHistory(UUID.randomUUID(), null, 51));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(chatRoomRepository, chatMessageRepository);
    }

    @Test
    void rejectsNonMemberBeforeLoadingMessages() {
        UUID roomId = UUID.randomUUID();
        UUID classId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(
                new ChatRoomEntity(classId, null, ChatRoomType.GENERAL)));
        when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
        when(classMembershipChecker.isMember(classId, userId)).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatHistoryService.getHistory(roomId, null, 50));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verifyNoInteractions(chatMessageRepository);
    }

    private ChatMessageEntity message(
            UUID id, UUID roomId, UUID userId, Instant createdAt, String body) {
        ChatMessageEntity message = mock(ChatMessageEntity.class);
        when(message.getId()).thenReturn(id);
        when(message.getRoomId()).thenReturn(roomId);
        when(message.getUserId()).thenReturn(userId);
        when(message.getKind()).thenReturn(ChatMessageKind.TEXT);
        when(message.getBody()).thenReturn(body);
        when(message.getStatus()).thenReturn(ChatMessageStatus.VISIBLE);
        when(message.getCreatedAt()).thenReturn(createdAt);
        return message;
    }

    private String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private String decode(String value) {
        return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
    }
}
