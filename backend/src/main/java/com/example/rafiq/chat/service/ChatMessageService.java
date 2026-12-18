package com.example.rafiq.chat.service;

import com.example.rafiq.chat.enums.ChatMessageKind;
import com.example.rafiq.chat.enums.ChatMessageStatus;
import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.AnnouncementPublisher;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.port.portModels.DeadlineAnnouncementRequest;
import com.example.rafiq.chat.repository.ChatMessageRepository;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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
  private final AnnouncementPublisher announcementPublisher;
  private final Clock clock;

  public ChatMessageService(
      ChatMessageRepository chatMessageRepository,
      ChatRoomRepository chatRoomRepository,
      ClassMembershipChecker classMembershipChecker,
      CurrentUserProvider currentUserProvider,
      ChatMuteService chatMuteService,
      ChatRateLimitService chatRateLimitService,
      ChatLinkFilterService chatLinkFilterService,
      AnnouncementPublisher announcementPublisher,
      Clock clock) {
    this.chatMessageRepository = chatMessageRepository;
    this.chatRoomRepository = chatRoomRepository;
    this.classMembershipChecker = classMembershipChecker;
    this.currentUserProvider = currentUserProvider;
    this.chatMuteService = chatMuteService;
    this.chatRateLimitService = chatRateLimitService;
    this.chatLinkFilterService = chatLinkFilterService;
    this.announcementPublisher = announcementPublisher;
    this.clock = clock;
  }

  @Transactional
  public ChatMessageEntity sendTextMessage(UUID roomId, String body) {
    return sendTextMessage(roomId, currentUserProvider.getCurrentUserId(), body);
  }

  @Transactional
  public ChatMessageEntity sendTextMessage(UUID roomId, UUID userId, String body) {
    return sendMessage(roomId, userId, body, null);
  }

  @Transactional
  public ChatMessageEntity sendMessage(UUID roomId, String body, UUID replyToId) {
    return sendMessage(roomId, currentUserProvider.getCurrentUserId(), body, replyToId);
  }

  @Transactional
  public ChatMessageEntity sendMessage(UUID roomId, UUID userId, String body, UUID replyToId) {
    return sendMessage(roomId, userId, body, replyToId, null);
  }

  @Transactional
  public ChatMessageEntity sendDeadlineAnnouncement(
      UUID roomId, String body, UUID replyToId, DeadlineDetails details) {
    return sendMessage(roomId, currentUserProvider.getCurrentUserId(), body, replyToId, details);
  }

  private ChatMessageEntity sendMessage(
      UUID roomId, UUID userId, String body, UUID replyToId, DeadlineDetails details) {
    if (roomId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Room ID is required");
    }
    validateBody(body);

    ChatRoomEntity room =
        chatRoomRepository
            .findById(roomId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat room was not found"));

    if (!classMembershipChecker.isMember(room.getClassId(), userId)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You must be a class member to send messages");
    }

    if (chatMuteService.isUserMuted(room.getClassId(), userId)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are muted in this class");
    }

    chatRateLimitService.checkRateLimit(userId);
    chatLinkFilterService.validateMessageContent(body);

    boolean announcement = room.getRoomType() == ChatRoomType.ANNOUNCEMENTS && replyToId == null;
    if (room.isLocked() || announcement) {
      var role = classMembershipChecker.getRole(room.getClassId(), userId).orElse(ClassRole.MEMBER);
      if (room.isLocked() && role == ClassRole.MEMBER) {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This room is locked");
      }
      if (announcement && !role.canManageAnnouncements()) {
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN,
            "Only class leaders, co-leaders, and moderators can post announcements");
      }
    }

    if (details != null && !announcement) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "A deadline requires a new post in the Announcements room");
    }

    if (replyToId != null) {
      chatMessageRepository
          .findByIdAndRoomId(replyToId, roomId)
          .filter(message -> message.getStatus() == ChatMessageStatus.VISIBLE)
          .orElseThrow(
              () ->
                  new ResponseStatusException(
                      HttpStatus.NOT_FOUND, "Reply target was not found in this room"));
    }

    ChatMessageKind kind = announcement ? ChatMessageKind.ANNOUNCEMENT : ChatMessageKind.TEXT;
    ChatMessageEntity message =
        new ChatMessageEntity(room.getId(), userId, kind, body, replyToId, null);
    if (details != null) {
      message.linkClassItem(publishDeadline(room.getClassId(), userId, body, details));
    }
    return chatMessageRepository.save(message);
  }

  private UUID publishDeadline(UUID classId, UUID userId, String body, DeadlineDetails details) {
    if (details.title() == null
        || details.title().isBlank()
        || details.subjectId() == null
        || details.deadline() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "An announcement title, subject and deadline are required");
    }
    if (!details.deadline().isAfter(clock.instant())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "The deadline must be in the future");
    }
    if (!classMembershipChecker.getSubjectIds(classId).contains(details.subjectId())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "The subject must belong to this class");
    }

    UUID classItemId =
        announcementPublisher.publishDeadlineAnnouncement(
            new DeadlineAnnouncementRequest(
                classId,
                details.subjectId(),
                userId,
                details.title().strip(),
                body,
                details.deadline()));
    if (classItemId == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "The class item could not be published");
    }
    return classItemId;
  }

  public record DeadlineDetails(String title, UUID subjectId, Instant deadline) {}

  private void validateBody(String body) {
    if (body == null || body.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message cannot be empty");
    }

    int characterCount = body.codePointCount(0, body.length());
    if (characterCount > MAX_MESSAGE_LENGTH) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message cannot exceed limit");
    }
  }
}
