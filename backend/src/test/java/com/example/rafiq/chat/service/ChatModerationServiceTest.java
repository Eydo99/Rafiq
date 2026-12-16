package com.example.rafiq.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.rafiq.chat.enums.ChatMessageKind;
import com.example.rafiq.chat.enums.ChatMessageStatus;
import com.example.rafiq.chat.enums.ChatModerationAction;
import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import com.example.rafiq.chat.persistence.ChatModerationLog;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.repository.ChatMessageRepository;
import com.example.rafiq.chat.repository.ChatModerationLogRepository;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ChatModerationServiceTest {

    private static final UUID CLASS_ID = UUID.randomUUID();
    private static final UUID ROOM_ID = UUID.randomUUID();
    private static final UUID MESSAGE_ID = UUID.randomUUID();
    private static final UUID AUTHOR_ID = UUID.randomUUID();
    private static final UUID LEADER_ID = UUID.randomUUID();
    private static final UUID OTHER_MEMBER_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");

    @Mock private ChatRoomRepository roomRepository;
    @Mock private ChatMessageRepository messageRepository;
    @Mock private ChatModerationLogRepository moderationLogRepository;
    @Mock private ClassMembershipChecker membershipChecker;
    @Mock private SimpMessagingTemplate messagingTemplate;

    private Clock fixedClock;
    private ChatModerationService service;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
        service =
                new ChatModerationService(
                        roomRepository,
                        messageRepository,
                        moderationLogRepository,
                        membershipChecker,
                        messagingTemplate,
                        fixedClock);
    }

    // --- Soft Delete Tests ---

    @Test
    void deleteMessage_byAuthor_marksDeletedByAuthor_logsAudit_andBroadcasts() {
        ChatMessageEntity message = visibleMessage(AUTHOR_ID);
        stubRoomAndMessage(message);
        when(membershipChecker.getRole(CLASS_ID, AUTHOR_ID))
                .thenReturn(Optional.of(ClassRole.MEMBER));
        when(messageRepository.save(any(ChatMessageEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        service.deleteMessage(CLASS_ID, ROOM_ID, MESSAGE_ID, AUTHOR_ID, "typo");

        assertThat(message.getStatus()).isEqualTo(ChatMessageStatus.DELETED_BY_AUTHOR);
        assertThat(message.getDeletedAt()).isEqualTo(NOW);
        assertThat(message.getDeletedBy()).isEqualTo(AUTHOR_ID);

        ArgumentCaptor<ChatModerationLog> logCaptor = ArgumentCaptor.forClass(ChatModerationLog.class);
        verify(moderationLogRepository).save(logCaptor.capture());
        ChatModerationLog savedLog = logCaptor.getValue();
        assertThat(savedLog.getAction()).isEqualTo(ChatModerationAction.DELETE_MESSAGE);
        assertThat(savedLog.getActorId()).isEqualTo(AUTHOR_ID);
        assertThat(savedLog.getTargetUserId()).isEqualTo(AUTHOR_ID);
        assertThat(savedLog.getMessageId()).isEqualTo(MESSAGE_ID);

        verify(messagingTemplate).convertAndSend(eq("/topic/rooms/" + ROOM_ID), any(Object.class));
    }

    @Test
    void deleteMessage_byLeader_marksRemovedByModerator_logsAudit_andBroadcasts() {
        ChatMessageEntity message = visibleMessage(AUTHOR_ID);
        stubRoomAndMessage(message);
        when(membershipChecker.getRole(CLASS_ID, LEADER_ID))
                .thenReturn(Optional.of(ClassRole.LEADER));
        when(messageRepository.save(any(ChatMessageEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        service.deleteMessage(CLASS_ID, ROOM_ID, MESSAGE_ID, LEADER_ID, "off-topic");

        assertThat(message.getStatus()).isEqualTo(ChatMessageStatus.REMOVED_BY_MODERATOR);
        assertThat(message.getDeletedAt()).isEqualTo(NOW);
        assertThat(message.getDeletedBy()).isEqualTo(LEADER_ID);

        ArgumentCaptor<ChatModerationLog> logCaptor = ArgumentCaptor.forClass(ChatModerationLog.class);
        verify(moderationLogRepository).save(logCaptor.capture());
        assertThat(logCaptor.getValue().getAction()).isEqualTo(ChatModerationAction.DELETE_MESSAGE);
        assertThat(logCaptor.getValue().getActorId()).isEqualTo(LEADER_ID);
        assertThat(logCaptor.getValue().getTargetUserId()).isEqualTo(AUTHOR_ID);

        verify(messagingTemplate).convertAndSend(eq("/topic/rooms/" + ROOM_ID), any(Object.class));
    }

    @Test
    void deleteMessage_byOtherMember_throwsForbidden() {
        ChatMessageEntity message = visibleMessage(AUTHOR_ID);
        stubRoomAndMessage(message);
        when(membershipChecker.getRole(CLASS_ID, OTHER_MEMBER_ID))
                .thenReturn(Optional.of(ClassRole.MEMBER));

        assertThatThrownBy(
                () -> service.deleteMessage(CLASS_ID, ROOM_ID, MESSAGE_ID, OTHER_MEMBER_ID, null))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        verify(messageRepository, never()).save(any());
        verify(moderationLogRepository, never()).save(any());
        verify(messagingTemplate, never()).convertAndSend(any(String.class), any(Object.class));
    }

    @Test
    void deleteMessage_byNonMember_throwsForbidden() {
        when(membershipChecker.getRole(CLASS_ID, OTHER_MEMBER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> service.deleteMessage(CLASS_ID, ROOM_ID, MESSAGE_ID, OTHER_MEMBER_ID, null))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void deleteMessage_whenNotFound_throwsNotFound() {
        when(membershipChecker.getRole(CLASS_ID, AUTHOR_ID))
                .thenReturn(Optional.of(ClassRole.MEMBER));
        when(roomRepository.findById(ROOM_ID)).thenReturn(Optional.of(room()));
        when(messageRepository.findByIdAndRoomId(MESSAGE_ID, ROOM_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> service.deleteMessage(CLASS_ID, ROOM_ID, MESSAGE_ID, AUTHOR_ID, null))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void deleteMessage_whenAlreadyDeleted_throwsConflict() {
        ChatMessageEntity message = deletedMessage(AUTHOR_ID, AUTHOR_ID, NOW.minusSeconds(5));
        stubRoomAndMessage(message);
        when(membershipChecker.getRole(CLASS_ID, AUTHOR_ID))
                .thenReturn(Optional.of(ClassRole.MEMBER));

        assertThatThrownBy(
                () -> service.deleteMessage(CLASS_ID, ROOM_ID, MESSAGE_ID, AUTHOR_ID, null))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    // --- Undo Delete Tests ---

    @Test
    void undoDeleteMessage_within15SecondsBySameActor_restoresMessage_logsAudit_andBroadcasts() {
        ChatMessageEntity message = deletedMessage(AUTHOR_ID, LEADER_ID, NOW.minusSeconds(10));
        stubRoomAndMessage(message);
        when(membershipChecker.getRole(CLASS_ID, LEADER_ID))
                .thenReturn(Optional.of(ClassRole.LEADER));
        when(messageRepository.save(any(ChatMessageEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        service.undoDeleteMessage(CLASS_ID, ROOM_ID, MESSAGE_ID, LEADER_ID);

        assertThat(message.getStatus()).isEqualTo(ChatMessageStatus.VISIBLE);
        assertThat(message.getDeletedAt()).isNull();
        assertThat(message.getDeletedBy()).isNull();

        ArgumentCaptor<ChatModerationLog> logCaptor = ArgumentCaptor.forClass(ChatModerationLog.class);
        verify(moderationLogRepository).save(logCaptor.capture());
        assertThat(logCaptor.getValue().getAction()).isEqualTo(ChatModerationAction.RESTORE_MESSAGE);
        assertThat(logCaptor.getValue().getActorId()).isEqualTo(LEADER_ID);

        verify(messagingTemplate).convertAndSend(eq("/topic/rooms/" + ROOM_ID), any(Object.class));
    }

    @Test
    void undoDeleteMessage_after15Seconds_throwsConflict() {
        ChatMessageEntity message = deletedMessage(AUTHOR_ID, AUTHOR_ID, NOW.minusSeconds(16));
        stubRoomAndMessage(message);
        when(membershipChecker.getRole(CLASS_ID, AUTHOR_ID))
                .thenReturn(Optional.of(ClassRole.MEMBER));

        assertThatThrownBy(() -> service.undoDeleteMessage(CLASS_ID, ROOM_ID, MESSAGE_ID, AUTHOR_ID))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);

        verify(messageRepository, never()).save(any());
    }

    @Test
    void undoDeleteMessage_byDifferentUser_throwsForbidden() {
        ChatMessageEntity message = deletedMessage(AUTHOR_ID, LEADER_ID, NOW.minusSeconds(5));
        stubRoomAndMessage(message);
        when(membershipChecker.getRole(CLASS_ID, AUTHOR_ID))
                .thenReturn(Optional.of(ClassRole.MEMBER));

        assertThatThrownBy(() -> service.undoDeleteMessage(CLASS_ID, ROOM_ID, MESSAGE_ID, AUTHOR_ID))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void undoDeleteMessage_whenMessageIsVisible_throwsConflict() {
        ChatMessageEntity message = visibleMessage(AUTHOR_ID);
        stubRoomAndMessage(message);
        when(membershipChecker.getRole(CLASS_ID, AUTHOR_ID))
                .thenReturn(Optional.of(ClassRole.MEMBER));

        assertThatThrownBy(() -> service.undoDeleteMessage(CLASS_ID, ROOM_ID, MESSAGE_ID, AUTHOR_ID))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    // --- Helpers ---

    private ChatRoomEntity room() {
        ChatRoomEntity room = new ChatRoomEntity(CLASS_ID, null, ChatRoomType.GENERAL);
        ReflectionTestUtils.setField(room, "id", ROOM_ID);
        return room;
    }

    private ChatMessageEntity visibleMessage(UUID senderId) {
        ChatMessageEntity msg =
                new ChatMessageEntity(
                        ROOM_ID, senderId, ChatMessageKind.TEXT, "Hello class", null, null);
        ReflectionTestUtils.setField(msg, "id", MESSAGE_ID);
        msg.setStatus(ChatMessageStatus.VISIBLE);
        return msg;
    }

    private ChatMessageEntity deletedMessage(UUID senderId, UUID deletedBy, Instant deletedAt) {
        ChatMessageEntity msg = visibleMessage(senderId);
        msg.setStatus(
                senderId.equals(deletedBy)
                        ? ChatMessageStatus.DELETED_BY_AUTHOR
                        : ChatMessageStatus.REMOVED_BY_MODERATOR);
        msg.setDeletedBy(deletedBy);
        msg.setDeletedAt(deletedAt);
        return msg;
    }

    private void stubRoomAndMessage(ChatMessageEntity message) {
        when(roomRepository.findById(ROOM_ID)).thenReturn(Optional.of(room()));
        when(messageRepository.findByIdAndRoomId(MESSAGE_ID, ROOM_ID))
                .thenReturn(Optional.of(message));
    }
}
