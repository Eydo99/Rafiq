package com.example.rafiq.chat.service;

import com.example.rafiq.chat.enums.ChatMessageKind;
import com.example.rafiq.chat.enums.ChatMessageStatus;
import com.example.rafiq.chat.enums.ChatModerationAction;
import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.repository.ChatMessageRepository;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ChatPinService {

  private final ChatMessageRepository messages;
  private final ChatRoomRepository rooms;
  private final ClassMembershipChecker membership;
  private final CurrentUserProvider currentUser;
  private final ChatAuditLogService auditLog;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  @Transactional
  public ChatMessageEntity pin(UUID messageId) {
    return setPinned(messageId, true);
  }

  @Transactional
  public void unpin(UUID messageId) {
    setPinned(messageId, false);
  }

  @Transactional(readOnly = true)
  public List<ChatMessageEntity> listPinned(UUID roomId) {
    UUID userId = currentUser.getCurrentUserId();
    ChatRoomEntity room = findRoom(roomId);
    if (!membership.isMember(room.getClassId(), userId)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You must be a class member");
    }
    return messages.findByRoomIdAndStatusAndPinnedAtIsNotNullOrderByPinnedAtDescIdDesc(
        roomId, ChatMessageStatus.VISIBLE);
  }

  private ChatMessageEntity setPinned(UUID messageId, boolean pinned) {
    UUID userId = currentUser.getCurrentUserId();
    ChatMessageEntity message =
        messages
            .findByIdForUpdate(messageId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));
    ChatRoomEntity room = findRoom(message.getRoomId());
    UUID classId = room.getClassId();
    if (!membership.isMember(classId, userId)
        || !membership.getRole(classId, userId).orElse(ClassRole.MEMBER).canManageAnnouncements()) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN,
          "Only class leaders, co-leaders, and moderators can pin or unpin announcements");
    }

    if (pinned
        && (room.getRoomType() != ChatRoomType.ANNOUNCEMENTS
            || message.getReplyToId() != null
            || message.getKind() == ChatMessageKind.SYSTEM
            || message.getStatus() != ChatMessageStatus.VISIBLE)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Only visible announcements can be pinned");
    }

    if (pinned == (message.getPinnedAt() != null)) {
      return message;
    }

    ChatModerationAction action;
    if (pinned) {
      message.pin(Instant.now(clock), userId);
      action = ChatModerationAction.PIN_MESSAGE;
    } else {
      message.unpin();
      action = ChatModerationAction.UNPIN_MESSAGE;
    }
    auditLog.log(classId, room.getId(), messageId, userId, message.getUserId(), action, null);
    events.publishEvent(new RoomPinsChanged(room.getId()));
    return message;
  }

  public record RoomPinsChanged(UUID roomId) {}

  private ChatRoomEntity findRoom(UUID roomId) {
    return rooms
        .findById(roomId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found"));
  }
}
