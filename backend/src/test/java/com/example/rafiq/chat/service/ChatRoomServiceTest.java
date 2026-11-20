package com.example.rafiq.chat.service;

import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatRoomServiceTest {

    @Mock
    private ChatRoomRepository chatRoomRepository;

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
}
