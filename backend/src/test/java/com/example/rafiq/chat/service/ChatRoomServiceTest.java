package com.example.rafiq.chat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ChatRoomServiceTest {

  @Mock private ChatRoomRepository chatRoomRepository;

  @Mock private ChatMessageRepository chatMessageRepository;

  @Mock private ChatReadStateRepository chatReadStateRepository;

  @Mock private ClassMembershipChecker classMembershipChecker;

  @Mock private CurrentUserProvider currentUserProvider;

  @InjectMocks private ChatRoomService chatRoomService;

  @Test
  void createsGeneralRoomForMemberWhenItDoesNotExist() {
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
            classId, ChatRoomType.GENERAL))
        .thenReturn(Optional.empty());
    when(chatRoomRepository.save(any(ChatRoomEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ChatRoomEntity room = chatRoomService.getOrCreateGeneralRoom(classId);

    assertEquals(classId, room.getClassId());
    assertEquals(ChatRoomType.GENERAL, room.getRoomType());
    assertEquals(null, room.getSubjectId());
    verify(chatRoomRepository).save(any(ChatRoomEntity.class));
  }

  @Test
  void returnsExistingGeneralRoomWithoutSavingAnother() {
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    ChatRoomEntity existingRoom = new ChatRoomEntity(classId, null, ChatRoomType.GENERAL);
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
            classId, ChatRoomType.GENERAL))
        .thenReturn(Optional.of(existingRoom));

    ChatRoomEntity room = chatRoomService.getOrCreateGeneralRoom(classId);

    assertSame(existingRoom, room);
    verify(chatRoomRepository, never()).save(any(ChatRoomEntity.class));
  }

  @Test
  void rejectsNonMemberBeforeLookingUpRoom() {
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(false);

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class, () -> chatRoomService.getOrCreateGeneralRoom(classId));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verifyNoInteractions(chatRoomRepository);
  }

  @Test
  void rejectsMissingClassId() {
    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class, () -> chatRoomService.getOrCreateGeneralRoom(null));

    assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    verifyNoInteractions(currentUserProvider, classMembershipChecker, chatRoomRepository);
  }

  @Test
  void provisionsAndListsGeneralAnnouncementsAndEverySubjectRoom() {
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    UUID firstSubjectId = UUID.randomUUID();
    UUID secondSubjectId = UUID.randomUUID();
    List<ChatRoomEntity> savedRooms = new ArrayList<>();
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
    when(classMembershipChecker.getSubjectIds(classId))
        .thenReturn(List.of(firstSubjectId, secondSubjectId));
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
            classId, ChatRoomType.GENERAL))
        .thenReturn(Optional.empty());
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
            classId, ChatRoomType.ANNOUNCEMENTS))
        .thenReturn(Optional.empty());
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectId(
            classId, ChatRoomType.SUBJECT, firstSubjectId))
        .thenReturn(Optional.empty());
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectId(
            classId, ChatRoomType.SUBJECT, secondSubjectId))
        .thenReturn(Optional.empty());
    when(chatRoomRepository.save(any(ChatRoomEntity.class)))
        .thenAnswer(
            invocation -> {
              ChatRoomEntity room = invocation.getArgument(0);
              savedRooms.add(room);
              return room;
            });
    when(chatRoomRepository.findAllByClassIdOrderByCreatedAtAsc(classId))
        .thenAnswer(invocation -> List.copyOf(savedRooms));

    List<ChatRoomEntity> rooms = chatRoomService.listRooms(classId);

    assertEquals(4, rooms.size());
    assertEquals(
        1, rooms.stream().filter(room -> room.getRoomType() == ChatRoomType.GENERAL).count());
    assertEquals(
        1, rooms.stream().filter(room -> room.getRoomType() == ChatRoomType.ANNOUNCEMENTS).count());
    List<ChatRoomEntity> subjectRooms =
        rooms.stream().filter(room -> room.getRoomType() == ChatRoomType.SUBJECT).toList();
    assertEquals(2, subjectRooms.size());
    assertEquals(
        List.of(firstSubjectId, secondSubjectId),
        subjectRooms.stream().map(ChatRoomEntity::getSubjectId).toList());
    assertEquals(classId, rooms.getFirst().getClassId());
    verify(chatRoomRepository, org.mockito.Mockito.times(4)).save(any(ChatRoomEntity.class));
  }

  @Test
  void returnsExistingRoomsWithoutCreatingDuplicates() {
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    UUID subjectId = UUID.randomUUID();
    List<ChatRoomEntity> existingRooms =
        List.of(
            new ChatRoomEntity(classId, null, ChatRoomType.GENERAL),
            new ChatRoomEntity(classId, null, ChatRoomType.ANNOUNCEMENTS),
            new ChatRoomEntity(classId, subjectId, ChatRoomType.SUBJECT));
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
    when(classMembershipChecker.getSubjectIds(classId)).thenReturn(List.of(subjectId));
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
            classId, ChatRoomType.GENERAL))
        .thenReturn(Optional.of(existingRooms.get(0)));
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
            classId, ChatRoomType.ANNOUNCEMENTS))
        .thenReturn(Optional.of(existingRooms.get(1)));
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectId(
            classId, ChatRoomType.SUBJECT, subjectId))
        .thenReturn(Optional.of(existingRooms.get(2)));
    when(chatRoomRepository.findAllByClassIdOrderByCreatedAtAsc(classId)).thenReturn(existingRooms);

    List<ChatRoomEntity> rooms = chatRoomService.listRooms(classId);

    assertSame(existingRooms, rooms);
    verify(chatRoomRepository, never()).save(any(ChatRoomEntity.class));
  }

  @Test
  void rejectsNonMemberBeforeLookingUpSubjectsOrRooms() {
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(false);

    ResponseStatusException exception =
        assertThrows(ResponseStatusException.class, () -> chatRoomService.listRooms(classId));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verify(classMembershipChecker, never()).getSubjectIds(classId);
    verifyNoInteractions(chatRoomRepository);
  }

  @Test
  void rejectsMissingClassIdBeforeCheckingIdentityOrMembership() {
    ResponseStatusException exception =
        assertThrows(ResponseStatusException.class, () -> chatRoomService.listRooms(null));

    assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    verifyNoInteractions(currentUserProvider, classMembershipChecker, chatRoomRepository);
  }

  @Test
  void openingRoomAdvancesOnlyTheCurrentMembersReadCursorToLatestVisibleMessage() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    UUID previousMessageId = UUID.randomUUID();
    UUID latestMessageId = UUID.randomUUID();
    ChatRoomEntity room = mock(ChatRoomEntity.class);
    ChatReadStateEntity readState = new ChatReadStateEntity(roomId, userId, previousMessageId);
    ChatMessageEntity latestMessage = mock(ChatMessageEntity.class);
    when(room.getClassId()).thenReturn(classId);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(room));
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
    when(chatReadStateRepository.findByRoomIdAndUserId(roomId, userId))
        .thenReturn(Optional.of(readState));
    when(chatMessageRepository.findFirstByRoomIdAndStatusOrderByCreatedAtDescIdDesc(
            roomId, ChatMessageStatus.VISIBLE))
        .thenReturn(Optional.of(latestMessage));
    when(latestMessage.getId()).thenReturn(latestMessageId);

    ChatRoomReadResult result = chatRoomService.markRoomRead(roomId);

    assertEquals(previousMessageId, result.previousReadMessageId());
    assertEquals(latestMessageId, result.lastReadMessageId());
    assertEquals(latestMessageId, readState.getLastReadMessageId());
    verify(chatReadStateRepository).initializeIfAbsent(roomId, userId);
    verify(chatReadStateRepository).save(readState);
    verify(chatMessageRepository)
        .findFirstByRoomIdAndStatusOrderByCreatedAtDescIdDesc(roomId, ChatMessageStatus.VISIBLE);
  }

  @Test
  void openingRoomWithNoVisibleMessagesClearsCursorAndReturnsNoNewBoundary() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    ChatRoomEntity room = mock(ChatRoomEntity.class);
    ChatReadStateEntity readState = new ChatReadStateEntity(roomId, userId, UUID.randomUUID());
    when(room.getClassId()).thenReturn(classId);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(room));
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
    when(chatReadStateRepository.findByRoomIdAndUserId(roomId, userId))
        .thenReturn(Optional.of(readState));
    when(chatMessageRepository.findFirstByRoomIdAndStatusOrderByCreatedAtDescIdDesc(
            roomId, ChatMessageStatus.VISIBLE))
        .thenReturn(Optional.empty());

    ChatRoomReadResult result = chatRoomService.markRoomRead(roomId);

    assertNull(result.lastReadMessageId());
    assertNull(readState.getLastReadMessageId());
    verify(chatReadStateRepository).save(readState);
  }

  @Test
  void rejectsNonMemberFromMarkingRoomRead() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    ChatRoomEntity room = mock(ChatRoomEntity.class);
    when(room.getClassId()).thenReturn(classId);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(room));
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(false);

    ResponseStatusException exception =
        assertThrows(ResponseStatusException.class, () -> chatRoomService.markRoomRead(roomId));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verifyNoInteractions(chatReadStateRepository, chatMessageRepository);
  }

  @Test
  void mutingRoomChangesPreferenceWithoutMovingReadCursor() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    UUID readMessageId = UUID.randomUUID();
    ChatRoomEntity room = mock(ChatRoomEntity.class);
    ChatReadStateEntity readState = new ChatReadStateEntity(roomId, userId, readMessageId);
    when(room.getClassId()).thenReturn(classId);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(room));
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
    when(chatReadStateRepository.findByRoomIdAndUserId(roomId, userId))
        .thenReturn(Optional.of(readState));

    chatRoomService.setRoomMuted(roomId, true);

    assertTrue(readState.isMuted());
    assertEquals(readMessageId, readState.getLastReadMessageId());
    verify(chatReadStateRepository).initializeIfAbsent(roomId, userId);
    verify(chatReadStateRepository).save(readState);
    verifyNoInteractions(chatMessageRepository);
  }

  @Test
  void rejectsNonMemberFromMutingRoom() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    ChatRoomEntity room = mock(ChatRoomEntity.class);
    when(room.getClassId()).thenReturn(classId);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(room));
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(false);

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class, () -> chatRoomService.setRoomMuted(roomId, true));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verifyNoInteractions(chatReadStateRepository, chatMessageRepository);
  }

  @Test
  void includesUnreadCountAndMutedStateInRoomListResult() {
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    UUID roomId = UUID.randomUUID();
    ChatRoomEntity generalRoom = mock(ChatRoomEntity.class);
    ChatRoomEntity announcementsRoom = mock(ChatRoomEntity.class);
    ChatRoomUnreadCountProjection generalState = mock(ChatRoomUnreadCountProjection.class);
    when(generalRoom.getId()).thenReturn(roomId);
    when(announcementsRoom.getId()).thenReturn(UUID.randomUUID());
    when(announcementsRoom.getRoomType()).thenReturn(ChatRoomType.ANNOUNCEMENTS);
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
    when(classMembershipChecker.getRole(classId, userId)).thenReturn(Optional.of(ClassRole.LEADER));
    when(classMembershipChecker.getMemberIds(classId))
        .thenReturn(List.of(userId, UUID.randomUUID(), userId));
    when(classMembershipChecker.getSubjectIds(classId)).thenReturn(List.of());
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
            classId, ChatRoomType.GENERAL))
        .thenReturn(Optional.of(generalRoom));
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
            classId, ChatRoomType.ANNOUNCEMENTS))
        .thenReturn(Optional.of(announcementsRoom));
    when(chatRoomRepository.findAllByClassIdOrderByCreatedAtAsc(classId))
        .thenReturn(List.of(generalRoom, announcementsRoom));
    when(chatMessageRepository.findUnreadCountsByClassIdAndUserId(classId, userId))
        .thenReturn(List.of(generalState));
    when(generalState.getRoomId()).thenReturn(roomId);
    when(generalState.getUnreadCount()).thenReturn(100);
    when(generalState.getMuted()).thenReturn(true);

    List<ChatRoomWithUnreadCount> results = chatRoomService.listRoomsWithUnreadCounts(classId);

    ChatRoomWithUnreadCount generalResult =
        results.stream().filter(result -> result.room() == generalRoom).findFirst().orElseThrow();
    ChatRoomWithUnreadCount announcementsResult =
        results.stream()
            .filter(result -> result.room() == announcementsRoom)
            .findFirst()
            .orElseThrow();
    assertEquals(100, generalResult.unreadCount());
    assertTrue(generalResult.muted());
    assertFalse(generalResult.canPinAnnouncements());
    assertFalse(generalResult.canPostAnnouncements());
    assertEquals(0, announcementsResult.unreadCount());
    assertFalse(announcementsResult.muted());
    assertTrue(announcementsResult.canPinAnnouncements());
    assertTrue(announcementsResult.canPostAnnouncements());
    assertEquals(2, announcementsResult.announcementMemberCount());
  }

  @Test
  void leaderLocksRoomAndCreatesGenericSystemMessage() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID leaderId = UUID.randomUUID();
    ChatRoomEntity room = room(roomId, classId, false);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(room));
    when(currentUserProvider.getCurrentUserId()).thenReturn(leaderId);
    when(classMembershipChecker.getRole(classId, leaderId))
        .thenReturn(Optional.of(ClassRole.LEADER));
    when(chatRoomRepository.save(room)).thenReturn(room);

    chatRoomService.lockRoom(roomId);

    verify(room).setLocked(true);
    verify(chatRoomRepository).save(room);
    ChatMessageEntity systemMessage = savedSystemMessage();
    assertEquals(roomId, systemMessage.getRoomId());
    assertEquals(leaderId, systemMessage.getUserId());
    assertEquals(ChatMessageKind.SYSTEM, systemMessage.getKind());
    assertEquals("A moderator locked this room", systemMessage.getBody());
  }

  @Test
  void moderatorUnlocksRoomAndCreatesGenericSystemMessage() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID moderatorId = UUID.randomUUID();
    ChatRoomEntity room = room(roomId, classId, true);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(room));
    when(currentUserProvider.getCurrentUserId()).thenReturn(moderatorId);
    when(classMembershipChecker.getRole(classId, moderatorId))
        .thenReturn(Optional.of(ClassRole.MODERATOR));
    when(chatRoomRepository.save(room)).thenReturn(room);

    chatRoomService.unlockRoom(roomId);

    verify(room).setLocked(false);
    verify(chatRoomRepository).save(room);
    ChatMessageEntity systemMessage = savedSystemMessage();
    assertEquals(roomId, systemMessage.getRoomId());
    assertEquals(moderatorId, systemMessage.getUserId());
    assertEquals(ChatMessageKind.SYSTEM, systemMessage.getKind());
    assertEquals("A moderator unlocked this room", systemMessage.getBody());
  }

  @Test
  void repeatingTheCurrentLockStateDoesNotSaveOrCreateAnotherSystemMessage() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID leaderId = UUID.randomUUID();
    ChatRoomEntity alreadyLockedRoom = mock(ChatRoomEntity.class);
    when(alreadyLockedRoom.getClassId()).thenReturn(classId);
    when(alreadyLockedRoom.isLocked()).thenReturn(true);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(alreadyLockedRoom));
    when(currentUserProvider.getCurrentUserId()).thenReturn(leaderId);
    when(classMembershipChecker.getRole(classId, leaderId))
        .thenReturn(Optional.of(ClassRole.LEADER));

    chatRoomService.lockRoom(roomId);

    verify(alreadyLockedRoom, never()).setLocked(any(Boolean.class));
    verify(chatRoomRepository, never()).save(any(ChatRoomEntity.class));
    verifyNoInteractions(chatMessageRepository);
  }

  @Test
  void repeatingUnlockForAnAlreadyUnlockedRoomDoesNotCreateSystemMessage() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID moderatorId = UUID.randomUUID();
    ChatRoomEntity alreadyUnlockedRoom = mock(ChatRoomEntity.class);
    when(alreadyUnlockedRoom.getClassId()).thenReturn(classId);
    when(alreadyUnlockedRoom.isLocked()).thenReturn(false);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(alreadyUnlockedRoom));
    when(currentUserProvider.getCurrentUserId()).thenReturn(moderatorId);
    when(classMembershipChecker.getRole(classId, moderatorId))
        .thenReturn(Optional.of(ClassRole.MODERATOR));

    chatRoomService.unlockRoom(roomId);

    verify(alreadyUnlockedRoom, never()).setLocked(any(Boolean.class));
    verify(chatRoomRepository, never()).save(any(ChatRoomEntity.class));
    verifyNoInteractions(chatMessageRepository);
  }

  @Test
  void rejectsMemberFromChangingRoomLock() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID memberId = UUID.randomUUID();
    ChatRoomEntity room = mock(ChatRoomEntity.class);
    when(room.getClassId()).thenReturn(classId);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(room));
    when(currentUserProvider.getCurrentUserId()).thenReturn(memberId);
    when(classMembershipChecker.getRole(classId, memberId))
        .thenReturn(Optional.of(ClassRole.MEMBER));

    ResponseStatusException exception =
        assertThrows(ResponseStatusException.class, () -> chatRoomService.lockRoom(roomId));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verify(room, never()).setLocked(any(Boolean.class));
    verify(chatRoomRepository, never()).save(any(ChatRoomEntity.class));
    verifyNoInteractions(chatMessageRepository);
  }

  @Test
  void rejectsRoomLockChangeWhenActorHasNoClassRole() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID outsiderId = UUID.randomUUID();
    ChatRoomEntity room = mock(ChatRoomEntity.class);
    when(room.getClassId()).thenReturn(classId);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(room));
    when(currentUserProvider.getCurrentUserId()).thenReturn(outsiderId);
    when(classMembershipChecker.getRole(classId, outsiderId)).thenReturn(Optional.empty());

    ResponseStatusException exception =
        assertThrows(ResponseStatusException.class, () -> chatRoomService.unlockRoom(roomId));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verify(room, never()).setLocked(any(Boolean.class));
    verify(chatRoomRepository, never()).save(any(ChatRoomEntity.class));
    verifyNoInteractions(chatMessageRepository);
  }

  @Test
  void returnsNotFoundWhenLockingUnknownRoom() {
    UUID roomId = UUID.randomUUID();
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.empty());

    ResponseStatusException exception =
        assertThrows(ResponseStatusException.class, () -> chatRoomService.lockRoom(roomId));

    assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    verifyNoInteractions(currentUserProvider, classMembershipChecker, chatMessageRepository);
  }

  @Test
  void rejectsMissingRoomIdBeforeLookingItUp() {
    ResponseStatusException exception =
        assertThrows(ResponseStatusException.class, () -> chatRoomService.lockRoom(null));

    assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    verifyNoInteractions(
        chatRoomRepository, currentUserProvider, classMembershipChecker, chatMessageRepository);
  }

  @Test
  void listRoomsWithUnreadCountsAttachesLatestMessageMasksDeletedAndLeavesEmptyRoomsNull() {
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    UUID generalRoomId = UUID.randomUUID();
    UUID announcementsRoomId = UUID.randomUUID();
    UUID subjectId = UUID.randomUUID();
    UUID subjectRoomId = UUID.randomUUID();

    ChatRoomEntity generalRoom = mock(ChatRoomEntity.class);
    when(generalRoom.getId()).thenReturn(generalRoomId);
    when(generalRoom.getRoomType()).thenReturn(ChatRoomType.GENERAL);

    ChatRoomEntity announcementsRoom = mock(ChatRoomEntity.class);
    when(announcementsRoom.getId()).thenReturn(announcementsRoomId);
    when(announcementsRoom.getRoomType()).thenReturn(ChatRoomType.ANNOUNCEMENTS);

    ChatRoomEntity subjectRoom = mock(ChatRoomEntity.class);
    when(subjectRoom.getId()).thenReturn(subjectRoomId);
    when(subjectRoom.getRoomType()).thenReturn(ChatRoomType.SUBJECT);

    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
    when(classMembershipChecker.getSubjectIds(classId)).thenReturn(List.of(subjectId));
    when(classMembershipChecker.getRole(classId, userId)).thenReturn(Optional.of(ClassRole.MEMBER));
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
            classId, ChatRoomType.GENERAL))
        .thenReturn(Optional.of(generalRoom));
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
            classId, ChatRoomType.ANNOUNCEMENTS))
        .thenReturn(Optional.of(announcementsRoom));
    when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectId(
            classId, ChatRoomType.SUBJECT, subjectId))
        .thenReturn(Optional.of(subjectRoom));
    when(chatRoomRepository.findAllByClassIdOrderByCreatedAtAsc(classId))
        .thenReturn(List.of(generalRoom, announcementsRoom, subjectRoom));
    when(chatMessageRepository.findUnreadCountsByClassIdAndUserId(classId, userId))
        .thenReturn(List.of());

    UUID visibleMsgId = UUID.randomUUID();
    UUID sender1 = UUID.randomUUID();
    Instant t1 = Instant.parse("2026-12-19T01:00:00Z");
    ChatRoomLastMessageProjection visibleProjection =
        lastMessageProjection(
            generalRoomId, visibleMsgId, "Hello class!", sender1, "ahmed", t1, false, true);

    UUID deletedMsgId = UUID.randomUUID();
    UUID sender2 = UUID.randomUUID();
    Instant t2 = Instant.parse("2026-12-19T02:00:00Z");
    ChatRoomLastMessageProjection deletedProjection =
        lastMessageProjection(
            announcementsRoomId,
            deletedMsgId,
            "Secret text that must be masked",
            sender2,
            "sara",
            t2,
            true,
            true);

    when(chatMessageRepository.findLatestMessagesByRoomIds(
            List.of(generalRoomId, announcementsRoomId, subjectRoomId)))
        .thenReturn(List.of(visibleProjection, deletedProjection));

    List<ChatRoomWithUnreadCount> result = chatRoomService.listRoomsWithUnreadCounts(classId);

    assertEquals(3, result.size());

    ChatRoomResponse.LastMessage generalLast = result.get(0).lastMessage();
    assertEquals(visibleMsgId, generalLast.id());
    assertEquals("Hello class!", generalLast.content());
    assertEquals(sender1, generalLast.senderId());
    assertEquals("ahmed", generalLast.senderUsername());
    assertEquals(t1, generalLast.createdAt());
    assertFalse(generalLast.deleted());
    assertTrue(generalLast.hasAttachment());

    ChatRoomResponse.LastMessage announcementsLast = result.get(1).lastMessage();
    assertEquals(deletedMsgId, announcementsLast.id());
    assertNull(announcementsLast.content());
    assertEquals(sender2, announcementsLast.senderId());
    assertEquals("sara", announcementsLast.senderUsername());
    assertEquals(t2, announcementsLast.createdAt());
    assertTrue(announcementsLast.deleted());
    assertFalse(announcementsLast.hasAttachment());

    assertNull(result.get(2).lastMessage());
    verify(chatMessageRepository)
        .findLatestMessagesByRoomIds(List.of(generalRoomId, announcementsRoomId, subjectRoomId));
  }

  private ChatRoomLastMessageProjection lastMessageProjection(
      UUID roomId,
      UUID messageId,
      String content,
      UUID senderId,
      String senderUsername,
      Instant createdAt,
      boolean deleted,
      boolean hasAttachment) {
    return new ChatRoomLastMessageProjection() {
      @Override
      public UUID getRoomId() {
        return roomId;
      }

      @Override
      public UUID getMessageId() {
        return messageId;
      }

      @Override
      public String getContent() {
        return content;
      }

      @Override
      public UUID getSenderId() {
        return senderId;
      }

      @Override
      public String getSenderUsername() {
        return senderUsername;
      }

      @Override
      public Instant getCreatedAt() {
        return createdAt;
      }

      @Override
      public boolean isDeleted() {
        return deleted;
      }

      @Override
      public boolean isHasAttachment() {
        return hasAttachment;
      }
    };
  }

  private ChatRoomEntity room(UUID roomId, UUID classId, boolean locked) {
    ChatRoomEntity room = mock(ChatRoomEntity.class);
    when(room.getId()).thenReturn(roomId);
    when(room.getClassId()).thenReturn(classId);
    when(room.isLocked()).thenReturn(locked);
    return room;
  }

  private ChatMessageEntity savedSystemMessage() {
    ArgumentCaptor<ChatMessageEntity> captor = ArgumentCaptor.forClass(ChatMessageEntity.class);
    verify(chatMessageRepository).save(captor.capture());
    return captor.getValue();
  }
}
