package com.example.rafiq.chat.service;

import com.example.rafiq.chat.api.ChatRoomResponse;
import com.example.rafiq.chat.enums.ChatMessageKind;
import com.example.rafiq.chat.enums.ChatMessageStatus;
import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import com.example.rafiq.chat.persistence.ChatReadStateEntity;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.repository.ChatMessageRepository;
import com.example.rafiq.chat.repository.ChatReadStateRepository;
import com.example.rafiq.chat.repository.ChatRoomLastMessageProjection;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import com.example.rafiq.chat.repository.ChatRoomUnreadCountProjection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ChatRoomService {

  private final ChatRoomRepository chatRoomRepository;
  private final ChatRoomCacheService chatRoomCacheService;
  private final ChatMessageRepository chatMessageRepository;
  private final ChatReadStateRepository chatReadStateRepository;
  private final ClassMembershipChecker classMembershipChecker;
  private final CurrentUserProvider currentUserProvider;

  public ChatRoomService(
      ChatRoomRepository chatRoomRepository,
      ChatRoomCacheService chatRoomCacheService,
      ChatMessageRepository chatMessageRepository,
      ChatReadStateRepository chatReadStateRepository,
      ClassMembershipChecker classMembershipChecker,
      CurrentUserProvider currentUserProvider) {
    this.chatRoomRepository = chatRoomRepository;
    this.chatRoomCacheService = chatRoomCacheService;
    this.chatMessageRepository = chatMessageRepository;
    this.chatReadStateRepository = chatReadStateRepository;
    this.classMembershipChecker = classMembershipChecker;
    this.currentUserProvider = currentUserProvider;
  }

  @Transactional(readOnly = true)
  public ClassRole getCurrentUserRole(UUID classId) {
    UUID userId = currentUserProvider.getCurrentUserId();
    return classMembershipChecker.getRole(classId, userId).orElse(ClassRole.MEMBER);
  }

  @Transactional
  public ChatRoomEntity getOrCreateGeneralRoom(UUID classId) {
    if (classId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Class ID is required");
    }

    UUID userId = currentUserProvider.getCurrentUserId();
    requireMembership(classId, userId);

    return ensureRoom(classId, ChatRoomType.GENERAL, null);
  }

  /**
   * Lists every chat room for a class, creating any missing standard rooms first. Room creation is
   * idempotent for repeated requests because each room is looked up by its unique
   * class/type/subject identity before it is saved.
   */
  @Transactional
  public List<ChatRoomEntity> listRooms(UUID classId) {
    if (classId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Class ID is required");
    }

    UUID userId = currentUserProvider.getCurrentUserId();
    requireMembership(classId, userId);

    List<UUID> expectedSubjectIds =
        classMembershipChecker.getSubjectIds(classId).stream().distinct().toList();
    List<ChatRoomEntity> cachedRooms = chatRoomCacheService.getRoomsForClass(classId);

    boolean hasGeneral =
        cachedRooms.stream().anyMatch(room -> room.getRoomType() == ChatRoomType.GENERAL);
    boolean hasAnnouncements =
        cachedRooms.stream().anyMatch(room -> room.getRoomType() == ChatRoomType.ANNOUNCEMENTS);
    boolean hasAllSubjects =
        expectedSubjectIds.stream()
            .allMatch(
                subjectId ->
                    cachedRooms.stream()
                        .anyMatch(
                            room ->
                                room.getRoomType() == ChatRoomType.SUBJECT
                                    && subjectId.equals(room.getSubjectId())));

    List<ChatRoomEntity> rooms = cachedRooms;
    if (!hasGeneral || !hasAnnouncements || !hasAllSubjects) {
      if (!hasGeneral) {
        ensureRoom(classId, ChatRoomType.GENERAL, null);
      }
      if (!hasAnnouncements) {
        ensureRoom(classId, ChatRoomType.ANNOUNCEMENTS, null);
      }
      for (UUID subjectId : expectedSubjectIds) {
        boolean exists =
            cachedRooms.stream()
                .anyMatch(
                    room ->
                        room.getRoomType() == ChatRoomType.SUBJECT
                            && subjectId.equals(room.getSubjectId()));
        if (!exists) {
          ensureRoom(classId, ChatRoomType.SUBJECT, subjectId);
        }
      }
      chatRoomCacheService.evictClassRooms(classId);
      rooms = chatRoomCacheService.getRoomsForClass(classId);
    }

    rooms.forEach(room -> chatReadStateRepository.initializeIfAbsent(room.getId(), userId));
    return rooms;
  }

  /** Returns the provisioned with unread counts for the signed-in member. */
  @Transactional
  public List<ChatRoomWithUnreadCount> listRoomsWithUnreadCounts(UUID classId) {
    List<ChatRoomEntity> rooms = listRooms(classId);
    UUID userId = currentUserProvider.getCurrentUserId();
    ClassRole role = classMembershipChecker.getRole(classId, userId).orElse(ClassRole.MEMBER);
    Integer announcementMemberCount =
        role.canManageAnnouncements()
            ? Math.toIntExact(
                classMembershipChecker.getMemberIds(classId).stream().distinct().count())
            : null;
    Map<UUID, ChatRoomUnreadCountProjection> roomReadStates =
        chatMessageRepository.findUnreadCountsByClassIdAndUserId(classId, userId).stream()
            .collect(Collectors.toMap(ChatRoomUnreadCountProjection::getRoomId, state -> state));

    List<UUID> roomIds = rooms.stream().map(ChatRoomEntity::getId).toList();
    Map<UUID, ChatRoomResponse.LastMessage> latestMessagesByRoomId =
        roomIds.isEmpty()
            ? Collections.emptyMap()
            : chatMessageRepository.findLatestMessagesByRoomIds(roomIds).stream()
                .collect(
                    Collectors.toMap(
                        ChatRoomLastMessageProjection::getRoomId,
                        ChatRoomResponse.LastMessage::from,
                        (first, second) -> first));

    return rooms.stream()
        .map(
            room -> {
              ChatRoomUnreadCountProjection state = roomReadStates.get(room.getId());
              int unreadCount = state == null ? 0 : state.getUnreadCount();
              boolean muted = state != null && state.getMuted();
              boolean canManageAnnouncements =
                  room.getRoomType() == ChatRoomType.ANNOUNCEMENTS && role.canManageAnnouncements();
              return new ChatRoomWithUnreadCount(
                  room,
                  unreadCount,
                  muted,
                  canManageAnnouncements,
                  canManageAnnouncements,
                  canManageAnnouncements ? announcementMemberCount : null,
                  latestMessagesByRoomId.get(room.getId()));
            })
        .toList();
  }

  /** Advances the signed-in member's read cursor to the latest visible message in this room. */
  @Transactional
  public ChatRoomReadResult markRoomRead(UUID roomId) {
    if (roomId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Room ID is required");
    }

    ChatRoomEntity room =
        chatRoomRepository
            .findById(roomId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat room was not found"));

    UUID userId = currentUserProvider.getCurrentUserId();
    if (!classMembershipChecker.isMember(room.getClassId(), userId)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You must be a class member to read this room");
    }

    chatReadStateRepository.initializeIfAbsent(roomId, userId);
    ChatReadStateEntity readState =
        chatReadStateRepository
            .findByRoomIdAndUserId(roomId, userId)
            .orElseThrow(
                () -> new IllegalStateException("Chat read state could not be initialized"));
    UUID previousReadMessageId = readState.getLastReadMessageId();
    UUID latestVisibleMessageId =
        chatMessageRepository
            .findFirstByRoomIdAndStatusOrderByCreatedAtDescIdDesc(roomId, ChatMessageStatus.VISIBLE)
            .map(ChatMessageEntity::getId)
            .orElse(null);

    readState.markReadThrough(latestVisibleMessageId);
    chatReadStateRepository.save(readState);

    return new ChatRoomReadResult(previousReadMessageId, latestVisibleMessageId);
  }

  /** Saves the signed-in member's mute preference without changing their read cursor. */
  @Transactional
  public void setRoomMuted(UUID roomId, boolean muted) {
    if (roomId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Room ID is required");
    }

    ChatRoomEntity room =
        chatRoomRepository
            .findById(roomId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat room was not found"));

    UUID userId = currentUserProvider.getCurrentUserId();
    if (!classMembershipChecker.isMember(room.getClassId(), userId)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You must be a class member to mute this room");
    }

    chatReadStateRepository.initializeIfAbsent(roomId, userId);
    ChatReadStateEntity readState =
        chatReadStateRepository
            .findByRoomIdAndUserId(roomId, userId)
            .orElseThrow(
                () -> new IllegalStateException("Chat read state could not be initialized"));
    readState.setMuted(muted);
    chatReadStateRepository.save(readState);
  }

  @Transactional
  public void lockRoom(UUID roomId) {
    changeRoomLock(roomId, true);
  }

  @Transactional
  public void unlockRoom(UUID roomId) {
    changeRoomLock(roomId, false);
  }

  private void changeRoomLock(UUID roomId, boolean locked) {
    if (roomId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Room ID is required");
    }

    ChatRoomEntity room =
        chatRoomRepository
            .findById(roomId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat room was not found"));

    UUID userId = currentUserProvider.getCurrentUserId();
    ClassRole role =
        classMembershipChecker
            .getRole(room.getClassId(), userId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only class leaders and moderators can change room locks"));
    if (role != ClassRole.LEADER && role != ClassRole.MODERATOR) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Only class leaders and moderators can change room locks");
    }

    if (room.isLocked() == locked) {
      return;
    }

    room.setLocked(locked);
    chatRoomRepository.save(room);
    chatRoomCacheService.evictClassRooms(room.getClassId());
    String body = locked ? "A moderator locked this room" : "A moderator unlocked this room";
    chatMessageRepository.save(
        new ChatMessageEntity(room.getId(), userId, ChatMessageKind.SYSTEM, body, null, null));
  }

  private ChatRoomEntity ensureRoom(UUID classId, ChatRoomType roomType, UUID subjectId) {
    if (subjectId == null) {
      return chatRoomRepository
          .findByClassIdAndRoomTypeAndSubjectIdIsNull(classId, roomType)
          .orElseGet(
              () -> {
                ChatRoomEntity saved =
                    chatRoomRepository.save(new ChatRoomEntity(classId, null, roomType));
                chatRoomCacheService.evictClassRooms(classId);
                return saved;
              });
    }

    return chatRoomRepository
        .findByClassIdAndRoomTypeAndSubjectId(classId, roomType, subjectId)
        .orElseGet(
            () -> {
              ChatRoomEntity saved =
                  chatRoomRepository.save(new ChatRoomEntity(classId, subjectId, roomType));
              chatRoomCacheService.evictClassRooms(classId);
              return saved;
            });
  }

  private void requireMembership(UUID classId, UUID userId) {
    if (!classMembershipChecker.isMember(classId, userId)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You must be a class member to access chat");
    }
  }
}
