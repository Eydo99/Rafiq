package com.example.rafiq.chat.websocket;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.chat.dto.WsClassSummaryEvent;
import com.example.rafiq.chat.dto.WsErrorEvent;
import com.example.rafiq.chat.dto.WsMessagePayload;
import com.example.rafiq.chat.dto.WsRoomEvent;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.service.ChatPinService.RoomPinsChanged;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatBroadcaster {

  private static final int PREVIEW_MAX_LENGTH = 80;

  private final SimpMessagingTemplate messagingTemplate;
  private final ApplicationUserRepository applicationUserRepository;
  private final ClassMembershipChecker classMembershipChecker;

  @TransactionalEventListener
  public void broadcastPinsChanged(RoomPinsChanged event) {
    var roomEvent =
        WsRoomEvent.builder()
            .eventType("PINS_CHANGED")
            .roomId(event.roomId())
            .timestamp(Instant.now())
            .build();
    messagingTemplate.convertAndSend("/topic/rooms/" + event.roomId(), roomEvent);
  }

  /**
   * Publishes a saved message to the open room topic AND a lightweight summary to the class sidebar
   * topic.
   */
  public void broadcastMessageCreated(
      UUID classId, ChatMessageEntity saved, String clientMessageId) {
    String senderUsername =
        applicationUserRepository
            .findById(saved.getUserId())
            .map(ApplicationUserEntity::getUsername)
            .orElse("Unknown User");
    String senderRole =
        classMembershipChecker
            .getRole(classId, saved.getUserId())
            .orElse(ClassRole.MEMBER)
            .name();
    WsMessagePayload payload =
        WsMessagePayload.from(saved, clientMessageId, senderUsername, senderRole);

    WsRoomEvent roomEvent =
        WsRoomEvent.builder()
            .eventType("MESSAGE_CREATED")
            .roomId(saved.getRoomId())
            .timestamp(Instant.now())
            .payload(payload)
            .build();

    // Full message to everyone currently viewing this room
    messagingTemplate.convertAndSend("/topic/rooms/" + saved.getRoomId(), roomEvent);

    // Tiny sidebar update to everyone in the class (for unread badges & last-message preview)
    WsClassSummaryEvent summaryEvent =
        WsClassSummaryEvent.builder()
            .roomId(saved.getRoomId())
            .messageId(saved.getId())
            .senderId(saved.getUserId())
            .senderUsername(senderUsername)
            .preview(buildPreview(saved.getBody()))
            .hasAttachment(saved.getAttachedItemId() != null)
            .createdAt(saved.getCreatedAt())
            .build();

    messagingTemplate.convertAndSend("/topic/classes/" + classId + "/summary", summaryEvent);

    log.debug(
        "Broadcasted messageId={} to room={} and class={} summary",
        saved.getId(),
        saved.getRoomId(),
        classId);
  }

  /** Sends a safe error frame only to the sender's private error queue. */
  public void sendErrorToUser(UUID userId, String code, String message, String clientMessageId) {
    WsErrorEvent errorEvent =
        WsErrorEvent.builder()
            .code(code)
            .message(message)
            .clientMessageId(clientMessageId)
            .timestamp(Instant.now())
            .build();

    messagingTemplate.convertAndSendToUser(userId.toString(), "/queue/errors", errorEvent);
  }

  private String buildPreview(String body) {
    if (body == null) {
      return "";
    }
    return body.length() <= PREVIEW_MAX_LENGTH ? body : body.substring(0, PREVIEW_MAX_LENGTH) + "…";
  }
}
