package com.example.rafiq.chat.websocket;

import com.example.rafiq.chat.dto.WsSendMessageRequest;
import com.example.rafiq.chat.enums.ChatMessageKind;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import com.example.rafiq.chat.service.ChatMessageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatWebSocketControllerTest {

    @Mock private ChatMessageService chatMessageService;
    @Mock private ChatRoomRepository chatRoomRepository;
    @Mock private ChatBroadcaster chatBroadcaster;

    private ChatWebSocketController controller;

    private final UUID roomId = UUID.randomUUID();
    private final UUID classId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        controller = new ChatWebSocketController(chatMessageService, chatRoomRepository, chatBroadcaster);
    }

    // --- Scenario 9: If DB save fails, nobody receives it and sender gets a safe error ---
    @Test
    @DisplayName("9. If save fails (DB down), nothing is broadcast and sender receives safe INTERNAL_ERROR")
    void sendMessage_whenDbFails_doesNotBroadcastAndNotifiesSender() {
        when(chatMessageService.sendTextMessage(roomId, userId, "Hello"))
                .thenThrow(new DataAccessResourceFailureException("Connection refused to postgres:5432"));

        WsSendMessageRequest request = WsSendMessageRequest.builder()
                .clientMessageId("client-msg-1")
                .body("Hello")
                .build();

        controller.sendMessage(roomId, request, new StompPrincipal(userId));

        verify(chatBroadcaster, never()).broadcastMessageCreated(any(), any(), any());
        verify(chatBroadcaster).sendErrorToUser(
                eq(userId),
                eq("INTERNAL_ERROR"),
                argThat(msg -> !msg.contains("postgres")), // No internal details leaked
                eq("client-msg-1")
        );
    }

    @Test
    @DisplayName("Design: Locked room rejection sends ROOM_LOCKED error to sender and broadcasts nothing")
    void sendMessage_whenRoomLocked_sendsRoomLockedError() {
        when(chatMessageService.sendTextMessage(roomId, userId, "Hello"))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "This room is locked. You can read but not send."));

        WsSendMessageRequest request = WsSendMessageRequest.builder()
                .clientMessageId("client-msg-2")
                .body("Hello")
                .build();

        controller.sendMessage(roomId, request, new StompPrincipal(userId));

        verify(chatBroadcaster, never()).broadcastMessageCreated(any(), any(), any());
        verify(chatBroadcaster).sendErrorToUser(
                eq(userId),
                eq("ROOM_LOCKED"),
                contains("locked"),
                eq("client-msg-2")
        );
    }

    @Test
    @DisplayName("Design: Successful send saves first, then broadcasts to room and class sidebar")
    void sendMessage_success_savesThenBroadcasts() {
        ChatMessageEntity saved = new ChatMessageEntity(roomId, userId, ChatMessageKind.TEXT, "Hello class", null, null);
        ChatRoomEntity room = mock(ChatRoomEntity.class);
        when(room.getClassId()).thenReturn(classId);
        when(chatMessageService.sendTextMessage(roomId, userId, "Hello class")).thenReturn(saved);
        when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(room));

        WsSendMessageRequest request = WsSendMessageRequest.builder()
                .clientMessageId("client-msg-3")
                .body("Hello class")
                .build();

        controller.sendMessage(roomId, request, new StompPrincipal(userId));

        var inOrder = inOrder(chatMessageService, chatBroadcaster);
        inOrder.verify(chatMessageService).sendTextMessage(roomId, userId, "Hello class");
        inOrder.verify(chatBroadcaster).broadcastMessageCreated(classId, saved, "client-msg-3");
    }
}