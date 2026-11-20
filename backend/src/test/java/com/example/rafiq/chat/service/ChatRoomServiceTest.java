package com.example.rafiq.chat.service;

import com.example.rafiq.chat.enums.ChatMessageKind;
import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.enums.ClassRole;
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
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class ChatRoomServiceTest {

    @Mock
    private ChatRoomRepository chatRoomRepository;

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @Mock
    private ClassMembershipChecker classMembershipChecker;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @InjectMocks
    private ChatRoomService chatRoomService;

    @Test
    void createsGeneralRoomForMemberWhenItDoesNotExist() {
        UUID classId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
        when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
        when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
                classId, ChatRoomType.GENERAL)).thenReturn(Optional.empty());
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
                classId, ChatRoomType.GENERAL)).thenReturn(Optional.of(existingRoom));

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

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatRoomService.getOrCreateGeneralRoom(classId));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verifyNoInteractions(chatRoomRepository);
    }

    @Test
    void rejectsMissingClassId() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatRoomService.getOrCreateGeneralRoom(null));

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
                classId, ChatRoomType.GENERAL)).thenReturn(Optional.empty());
        when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
                classId, ChatRoomType.ANNOUNCEMENTS)).thenReturn(Optional.empty());
        when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectId(
                classId, ChatRoomType.SUBJECT, firstSubjectId)).thenReturn(Optional.empty());
        when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectId(
                classId, ChatRoomType.SUBJECT, secondSubjectId)).thenReturn(Optional.empty());
        when(chatRoomRepository.save(any(ChatRoomEntity.class))).thenAnswer(invocation -> {
            ChatRoomEntity room = invocation.getArgument(0);
            savedRooms.add(room);
            return room;
        });
        when(chatRoomRepository.findAllByClassIdOrderByCreatedAtAsc(classId))
                .thenAnswer(invocation -> List.copyOf(savedRooms));

        List<ChatRoomEntity> rooms = chatRoomService.listRooms(classId);

        assertEquals(4, rooms.size());
        assertEquals(1, rooms.stream().filter(room -> room.getRoomType() == ChatRoomType.GENERAL).count());
        assertEquals(1, rooms.stream().filter(room -> room.getRoomType() == ChatRoomType.ANNOUNCEMENTS).count());
        List<ChatRoomEntity> subjectRooms = rooms.stream()
                .filter(room -> room.getRoomType() == ChatRoomType.SUBJECT)
                .toList();
        assertEquals(2, subjectRooms.size());
        assertEquals(List.of(firstSubjectId, secondSubjectId),
                subjectRooms.stream().map(ChatRoomEntity::getSubjectId).toList());
        assertEquals(classId, rooms.getFirst().getClassId());
        verify(chatRoomRepository, org.mockito.Mockito.times(4)).save(any(ChatRoomEntity.class));
    }

    @Test
    void returnsExistingRoomsWithoutCreatingDuplicates() {
        UUID classId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID subjectId = UUID.randomUUID();
        List<ChatRoomEntity> existingRooms = List.of(
                new ChatRoomEntity(classId, null, ChatRoomType.GENERAL),
                new ChatRoomEntity(classId, null, ChatRoomType.ANNOUNCEMENTS),
                new ChatRoomEntity(classId, subjectId, ChatRoomType.SUBJECT));
        when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
        when(classMembershipChecker.isMember(classId, userId)).thenReturn(true);
        when(classMembershipChecker.getSubjectIds(classId)).thenReturn(List.of(subjectId));
        when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
                classId, ChatRoomType.GENERAL)).thenReturn(Optional.of(existingRooms.get(0)));
        when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(
                classId, ChatRoomType.ANNOUNCEMENTS)).thenReturn(Optional.of(existingRooms.get(1)));
        when(chatRoomRepository.findByClassIdAndRoomTypeAndSubjectId(
                classId, ChatRoomType.SUBJECT, subjectId)).thenReturn(Optional.of(existingRooms.get(2)));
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

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatRoomService.listRooms(classId));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(classMembershipChecker, never()).getSubjectIds(classId);
        verifyNoInteractions(chatRoomRepository);
    }

    @Test
    void rejectsMissingClassIdBeforeCheckingIdentityOrMembership() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatRoomService.listRooms(null));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(currentUserProvider, classMembershipChecker, chatRoomRepository);
    }

    @Test
    void leaderLocksRoomAndCreatesGenericSystemMessage() {
        UUID roomId = UUID.randomUUID();
        UUID classId = UUID.randomUUID();
        UUID leaderId = UUID.randomUUID();
        ChatRoomEntity room = room(roomId, classId, false);
        when(chatRoomRepository.findById(roomId)).thenReturn(Optional.of(room));
        when(currentUserProvider.getCurrentUserId()).thenReturn(leaderId);
        when(classMembershipChecker.getRole(classId, leaderId)).thenReturn(Optional.of(ClassRole.LEADER));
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
        when(classMembershipChecker.getRole(classId, leaderId)).thenReturn(Optional.of(ClassRole.LEADER));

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
        when(classMembershipChecker.getRole(classId, memberId)).thenReturn(Optional.of(ClassRole.MEMBER));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatRoomService.lockRoom(roomId));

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

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatRoomService.unlockRoom(roomId));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(room, never()).setLocked(any(Boolean.class));
        verify(chatRoomRepository, never()).save(any(ChatRoomEntity.class));
        verifyNoInteractions(chatMessageRepository);
    }

    @Test
    void returnsNotFoundWhenLockingUnknownRoom() {
        UUID roomId = UUID.randomUUID();
        when(chatRoomRepository.findById(roomId)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatRoomService.lockRoom(roomId));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verifyNoInteractions(currentUserProvider, classMembershipChecker, chatMessageRepository);
    }

    @Test
    void rejectsMissingRoomIdBeforeLookingItUp() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatRoomService.lockRoom(null));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(chatRoomRepository, currentUserProvider,
                classMembershipChecker, chatMessageRepository);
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
