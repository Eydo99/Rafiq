package com.example.rafiq.chat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.rafiq.chat.api.ChatMessageResponse;
import com.example.rafiq.chat.enums.ChatMessageKind;
import com.example.rafiq.chat.enums.ChatMessageStatus;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.AnnouncementPublisher;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.repository.ChatMessageRepository;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import java.time.Clock;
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
class ChatMessageServiceTest {

  @Mock private ChatMessageRepository chatMessageRepository;

  @Mock private ChatRoomRepository chatRoomRepository;

  @Mock private ClassMembershipChecker classMembershipChecker;

  @Mock private CurrentUserProvider currentUserProvider;

  @Mock private ChatMuteService chatMuteService;

  @Mock private ChatRateLimitService chatRateLimitService;

  @Mock private ChatLinkFilterService chatLinkFilterService;

  @Mock private AnnouncementPublisher announcementPublisher;
  @Mock private Clock clock;

  @InjectMocks private ChatMessageService chatMessageService;

  @Test
  void savesTextMessageForRoomMember() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    ChatRoomEntity room = mock(ChatRoomEntity.class);
    when(room.getId()).thenReturn(roomId);
    when(room.getClassId()).thenReturn(classId);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(room));
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
    when(chatMessageRepository.save(any(ChatMessageEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ChatMessageEntity saved = chatMessageService.sendTextMessage(roomId, "Hello class");

    ArgumentCaptor<ChatMessageEntity> captor = ArgumentCaptor.forClass(ChatMessageEntity.class);
    verify(chatMessageRepository).save(captor.capture());
    assertEquals(roomId, saved.getRoomId());
    assertEquals(userId, saved.getUserId());
    assertEquals("Hello class", saved.getBody());
    assertEquals(ChatMessageKind.TEXT, saved.getKind());
    assertEquals(ChatMessageStatus.VISIBLE, saved.getStatus());
    assertEquals("Hello class", captor.getValue().getBody());
  }

  @Test
  void acceptsTwoThousandUnicodeCharacters() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    String body = "😀".repeat(ChatMessageService.MAX_MESSAGE_LENGTH);
    ChatRoomEntity room = mock(ChatRoomEntity.class);
    when(room.getId()).thenReturn(roomId);
    when(room.getClassId()).thenReturn(classId);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(room));
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
    when(chatMessageRepository.save(any(ChatMessageEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ChatMessageEntity saved = chatMessageService.sendTextMessage(roomId, body);

    assertEquals(body, saved.getBody());
  }

  @Test
  void rejectsBlankMessageWithoutQueryingRepositories() {
    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () -> chatMessageService.sendTextMessage(UUID.randomUUID(), "   "));

    assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    verifyNoInteractions(chatRoomRepository, chatMessageRepository);
  }

  @Test
  void rejectsMessageLongerThanTwoThousandCharacters() {
    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () ->
                chatMessageService.sendTextMessage(
                    UUID.randomUUID(), "x".repeat(ChatMessageService.MAX_MESSAGE_LENGTH + 1)));

    assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    verifyNoInteractions(chatRoomRepository, chatMessageRepository);
  }

  @Test
  void rejectsNonMemberWithoutSavingMessage() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    when(chatRoomRepository.findById(roomId))
        .thenReturn(Optional.of(new ChatRoomEntity(classId, null, null)));
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(false);

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () -> chatMessageService.sendTextMessage(roomId, "Hello class"));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verify(chatMessageRepository, never()).save(any(ChatMessageEntity.class));
  }

  @Test
  void rejectsOrdinaryMemberFromSendingToLockedRoom() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID memberId = UUID.randomUUID();
    ChatRoomEntity lockedRoom = mock(ChatRoomEntity.class);
    when(lockedRoom.getClassId()).thenReturn(classId);
    when(lockedRoom.isLocked()).thenReturn(true);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(lockedRoom));
    when(currentUserProvider.getCurrentUserId()).thenReturn(memberId);
    when(classMembershipChecker.isMember(classId, memberId)).thenReturn(true);
    when(classMembershipChecker.getRole(classId, memberId))
        .thenReturn(Optional.of(ClassRole.MEMBER));

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () -> chatMessageService.sendTextMessage(roomId, "Please unlock this room"));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verify(chatMessageRepository, never()).save(any(ChatMessageEntity.class));
  }

  @Test
  void rejectsLockedRoomSendWhenMemberRoleIsMissing() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID memberId = UUID.randomUUID();
    ChatRoomEntity lockedRoom = mock(ChatRoomEntity.class);
    when(lockedRoom.getClassId()).thenReturn(classId);
    when(lockedRoom.isLocked()).thenReturn(true);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(lockedRoom));
    when(currentUserProvider.getCurrentUserId()).thenReturn(memberId);
    when(classMembershipChecker.isMember(classId, memberId)).thenReturn(true);
    when(classMembershipChecker.getRole(classId, memberId)).thenReturn(Optional.empty());

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () -> chatMessageService.sendTextMessage(roomId, "Hello"));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verify(chatMessageRepository, never()).save(any(ChatMessageEntity.class));
  }

  @Test
  void allowsClassLeaderAndModeratorsToSendToLockedRoom() {
    assertLockedRoomSendAllowed(ClassRole.LEADER);
    assertLockedRoomSendAllowed(ClassRole.MODERATOR);
    verify(chatMessageRepository, times(2)).save(any(ChatMessageEntity.class));
  }

  private void assertLockedRoomSendAllowed(ClassRole role) {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    ChatRoomEntity lockedRoom = mock(ChatRoomEntity.class);
    when(lockedRoom.getId()).thenReturn(roomId);
    when(lockedRoom.getClassId()).thenReturn(classId);
    when(lockedRoom.isLocked()).thenReturn(true);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(lockedRoom));
    when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
    when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
    when(classMembershipChecker.getRole(classId, userId)).thenReturn(Optional.of(role));
    when(chatMessageRepository.save(any(ChatMessageEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ChatMessageEntity saved = chatMessageService.sendTextMessage(roomId, "Important update");

    assertEquals(roomId, saved.getRoomId());
    assertEquals(userId, saved.getUserId());
    assertEquals("Important update", saved.getBody());
  }

  @Test
  void doesNotLookUpRoleWhenRoomIsUnlocked() {
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID memberId = UUID.randomUUID();
    ChatRoomEntity unlockedRoom = mock(ChatRoomEntity.class);
    when(unlockedRoom.getId()).thenReturn(roomId);
    when(unlockedRoom.getClassId()).thenReturn(classId);
    when(unlockedRoom.isLocked()).thenReturn(false);
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(unlockedRoom));
    when(currentUserProvider.getCurrentUserId()).thenReturn(memberId);
    when(classMembershipChecker.isMember(classId, memberId)).thenReturn(true);
    when(chatMessageRepository.save(any(ChatMessageEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ChatMessageEntity saved = chatMessageService.sendTextMessage(roomId, "Open discussion");

    assertEquals("Open discussion", saved.getBody());
    verify(classMembershipChecker, never()).getRole(classId, memberId);
    verify(chatMessageRepository).save(any(ChatMessageEntity.class));
  }

  @Test
  void returnsNotFoundWhenRoomDoesNotExist() {
    UUID roomId = UUID.randomUUID();
    when(chatRoomRepository.findById(roomId)).thenReturn(Optional.empty());

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () -> chatMessageService.sendTextMessage(roomId, "Hello class"));

    assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    verifyNoInteractions(classMembershipChecker, chatMessageRepository);
  }

  @Test
  void responseFrom_visibleMessage_returnsOriginalBody() {
    ChatMessageEntity entity =
        new ChatMessageEntity(
            UUID.randomUUID(), UUID.randomUUID(), ChatMessageKind.TEXT, "Visible text", null, null);
    entity.setStatus(ChatMessageStatus.VISIBLE);

    ChatMessageResponse response = ChatMessageResponse.from(entity);

    assertEquals(ChatMessageStatus.VISIBLE, response.status());
    assertEquals("Visible text", response.body());
  }

  @Test
  void responseFrom_deletedByAuthor_masksBodyToEmptyString() {
    ChatMessageEntity entity =
        new ChatMessageEntity(
            UUID.randomUUID(),
            UUID.randomUUID(),
            ChatMessageKind.TEXT,
            "Secret deleted text",
            null,
            null);
    entity.setStatus(ChatMessageStatus.DELETED_BY_AUTHOR);

    ChatMessageResponse response = ChatMessageResponse.from(entity);

    assertEquals(ChatMessageStatus.DELETED_BY_AUTHOR, response.status());
    assertEquals("", response.body());
  }

  @Test
  void responseFrom_removedByModerator_masksBodyToEmptyString() {
    ChatMessageEntity entity =
        new ChatMessageEntity(
            UUID.randomUUID(),
            UUID.randomUUID(),
            ChatMessageKind.TEXT,
            "Moderated text",
            null,
            null);
    entity.setStatus(ChatMessageStatus.REMOVED_BY_MODERATOR);

    ChatMessageResponse response = ChatMessageResponse.from(entity);

    assertEquals(ChatMessageStatus.REMOVED_BY_MODERATOR, response.status());
    assertEquals("", response.body());
  }
}
