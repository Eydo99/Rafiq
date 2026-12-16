package com.example.rafiq.chat.service;

import com.example.rafiq.chat.enums.ChatMessageStatus;
import com.example.rafiq.chat.enums.ChatModerationAction;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.enums.MuteDuration;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import com.example.rafiq.chat.persistence.ChatModerationLog;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.repository.ChatMessageRepository;
import com.example.rafiq.chat.repository.ChatModerationLogRepository;
import com.example.rafiq.chat.repository.ChatMuteRepository;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ChatModerationService {

  private static final long UNDO_WINDOW_SECONDS = 15L;

  private final ChatRoomRepository roomRepository;
  private final ChatMessageRepository messageRepository;
  private final ChatModerationLogRepository moderationLogRepository;
  private final ChatMuteRepository muteRepository;
  private final ClassMembershipChecker membershipChecker;
  private final SimpMessagingTemplate messagingTemplate;
  private final Clock clock;

  public ChatModerationService(
      ChatRoomRepository roomRepository,
      ChatMessageRepository messageRepository,
      ChatModerationLogRepository moderationLogRepository,
      ChatMuteRepository muteRepository,
      ClassMembershipChecker membershipChecker,
      SimpMessagingTemplate messagingTemplate,
      Clock clock) {
    this.roomRepository = roomRepository;
    this.messageRepository = messageRepository;
    this.moderationLogRepository = moderationLogRepository;
    this.muteRepository = muteRepository;
    this.membershipChecker = membershipChecker;
    this.messagingTemplate = messagingTemplate;
    this.clock = clock;
  }

  @Transactional
  public void deleteMessage(
      UUID classId, UUID roomId, UUID messageId, UUID actorId, String reason) {
    ClassRole role =
        membershipChecker
            .getRole(classId, actorId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a class member"));

    ChatMessageEntity message = loadMessageInClass(classId, roomId, messageId);

    if (message.getStatus() != ChatMessageStatus.VISIBLE) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Message is already deleted");
    }

    boolean isAuthor = message.getUserId().equals(actorId);
    boolean isModOrLeader = role == ClassRole.LEADER || role == ClassRole.MODERATOR;

    if (!isAuthor && !isModOrLeader) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Cannot delete another user's message");
    }

    ChatMessageStatus newStatus =
        isAuthor ? ChatMessageStatus.DELETED_BY_AUTHOR : ChatMessageStatus.REMOVED_BY_MODERATOR;

    Instant now = Instant.now(clock);
    message.setStatus(newStatus);
    message.setDeletedAt(now);
    message.setDeletedBy(actorId);
    messageRepository.save(message);

    saveAuditLog(
        classId,
        roomId,
        messageId,
        actorId,
        message.getUserId(),
        ChatModerationAction.DELETE_MESSAGE,
        reason);

    messagingTemplate.convertAndSend(
        "/topic/rooms/" + roomId,
        (Object)
            Map.of("type", "MESSAGE_DELETED", "messageId", messageId, "status", newStatus.name()));
  }

  @Transactional
  public void undoDeleteMessage(UUID classId, UUID roomId, UUID messageId, UUID actorId) {
    membershipChecker
        .getRole(classId, actorId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a class member"));

    ChatMessageEntity message = loadMessageInClass(classId, roomId, messageId);

    if (message.getStatus() == ChatMessageStatus.VISIBLE) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Message is not deleted");
    }

    if (!actorId.equals(message.getDeletedBy())) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Only the user who deleted the message can undo");
    }

    Instant deadline = message.getDeletedAt().plusSeconds(UNDO_WINDOW_SECONDS);
    if (Instant.now(clock).isAfter(deadline)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Undo window has expired");
    }

    message.setStatus(ChatMessageStatus.VISIBLE);
    message.setDeletedAt(null);
    message.setDeletedBy(null);
    messageRepository.save(message);

    saveAuditLog(
        classId,
        roomId,
        messageId,
        actorId,
        message.getUserId(),
        ChatModerationAction.RESTORE_MESSAGE,
        null);

    messagingTemplate.convertAndSend(
        "/topic/rooms/" + roomId,
        (Object)
            Map.of(
                "type",
                "MESSAGE_RESTORED",
                "messageId",
                messageId,
                "status",
                ChatMessageStatus.VISIBLE.name()));
  }

  public void muteUser(
      UUID classId, UUID targetUserId, UUID actorId, MuteDuration duration, String reason) {
    throw new UnsupportedOperationException("Not implemented yet");
  }

  public void unmuteUser(UUID classId, UUID targetUserId, UUID actorId) {
    throw new UnsupportedOperationException("Not implemented yet");
  }

  public boolean isUserMuted(UUID classId, UUID userId) {
    throw new UnsupportedOperationException("Not implemented yet");
  }

  private ChatMessageEntity loadMessageInClass(UUID classId, UUID roomId, UUID messageId) {
    roomRepository
        .findById(roomId)
        .filter(room -> room.getClassId().equals(classId))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found"));

    return messageRepository
        .findByIdAndRoomId(messageId, roomId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));
  }

  private void saveAuditLog(
      UUID classId,
      UUID roomId,
      UUID messageId,
      UUID actorId,
      UUID targetUserId,
      ChatModerationAction action,
      String reason) {
    ChatModerationLog log = new ChatModerationLog();
    log.setClassId(classId);
    log.setRoomId(roomId);
    log.setMessageId(messageId);
    log.setActorId(actorId);
    log.setTargetUserId(targetUserId);
    log.setAction(action);
    log.setReason(reason);
    moderationLogRepository.save(log);
  }
}
