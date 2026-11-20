package com.example.rafiq.chat.websocket;

import com.example.rafiq.chat.dto.WsSendMessageRequest;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import com.example.rafiq.chat.service.ChatMessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.UUID;

@Slf4j
@Controller
@RequiredArgsConstructor
public class ChatWebSocketController {

    private final ChatMessageService chatMessageService;
    private final ChatRoomRepository chatRoomRepository;
    private final ChatBroadcaster chatBroadcaster;

    @MessageMapping("/rooms/{roomId}/send")
    public void sendMessage(
            @DestinationVariable UUID roomId,
            @Payload WsSendMessageRequest request,
            Principal principal) {

        if (!(principal instanceof StompPrincipal(UUID userId))) {
            log.warn("Rejected WS send without valid StompPrincipal for room={}", roomId);
            return;
        }

        String clientMessageId = request != null ? request.getClientMessageId() : null;

        try {
            String body = request != null ? request.getBody() : null;

            //  Validate and save to DB first
            ChatMessageEntity saved = chatMessageService.sendTextMessage(roomId, userId, body);

            // Resolve classId for the sidebar summary broadcast
            UUID classId = chatRoomRepository.findById(roomId)
                    .map(ChatRoomEntity::getClassId)
                    .orElseThrow();

            chatBroadcaster.broadcastMessageCreated(classId, saved, clientMessageId);

        } catch (ResponseStatusException ex) {
            String code = mapErrorCode(ex);
            String safeMessage = ex.getReason() != null ? ex.getReason() : "Message could not be sent.";
            log.warn("WS send rejected for userId={} room={}: {} ({})", userId, roomId, code, safeMessage);
            chatBroadcaster.sendErrorToUser(userId, code, safeMessage, clientMessageId);

        } catch (Exception ex) {
            // DB down or unexpected failure
            log.error("Unexpected error while sending WS message for userId={} room={}", userId, roomId, ex);
            chatBroadcaster.sendErrorToUser(
                    userId,
                    "INTERNAL_ERROR",
                    "Could not send message right now. Please retry.",
                    clientMessageId
            );
        }
    }

    private String mapErrorCode(ResponseStatusException ex) {
        if (ex.getStatusCode() == HttpStatus.BAD_REQUEST) {
            return "VALIDATION_ERROR";
        }
        if (ex.getStatusCode() == HttpStatus.FORBIDDEN) {
            String reason = ex.getReason() != null ? ex.getReason().toLowerCase() : "";
            return reason.contains("locked") ? "ROOM_LOCKED" : "FORBIDDEN";
        }
        if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
            return "NOT_FOUND";
        }
        return "ERROR";
    }
}