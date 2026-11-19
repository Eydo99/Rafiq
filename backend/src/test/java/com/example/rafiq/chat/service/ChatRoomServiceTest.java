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
}
