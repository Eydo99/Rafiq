package com.example.rafiq.chat.websocket;

import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StompAuthChannelInterceptorTest {

    @Mock private CurrentUserProvider currentUserProvider;
    @Mock private ClassMembershipChecker classMembershipChecker;
    @Mock private ChatRoomRepository chatRoomRepository;
    @Mock private MessageChannel channel;

    private StompAuthChannelInterceptor interceptor;

    private final UUID classA = UUID.randomUUID();
    private final UUID classB = UUID.randomUUID();
    private final UUID roomInClassA = UUID.randomUUID();
    private final UUID roomInClassB = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        var authService = new StompAuthorizationService(
                currentUserProvider, classMembershipChecker, chatRoomRepository);
        interceptor = new StompAuthChannelInterceptor(
                authService,
                new StompDestinationParser(),
                new StompSessionSubscriptionTracker());
    }


    // --- Scenario 1: Valid token connects ---
    @Test
    @DisplayName("1. Valid token on CONNECT attaches StompPrincipal and succeeds")
    void connect_validToken_succeeds() {
        when(currentUserProvider.resolveUserIdFromToken("Bearer valid-token"))
                .thenReturn(Optional.of(userId));

        StompHeaderAccessor accessor = createAccessor(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", "Bearer valid-token");
        Map<String, Object> sessionAttrs = new HashMap<>();
        accessor.setSessionAttributes(sessionAttrs);

        Message<?> result = interceptor.preSend(toMessage(accessor), channel);

        assertThat(result).isNotNull();
        assertThat(accessor.getUser()).isInstanceOf(StompPrincipal.class);
        assertThat(((StompPrincipal) accessor.getUser()).userId()).isEqualTo(userId);
        assertThat(sessionAttrs).containsEntry(StompAuthChannelInterceptor.SESSION_TOKEN_KEY, "Bearer valid-token");
    }

    // --- Scenario 2: Invalid or missing token refused ---
    @Test
    @DisplayName("2. Invalid token on CONNECT is refused with UNAUTHORIZED")
    void connect_invalidToken_refused() {
        when(currentUserProvider.resolveUserIdFromToken("Bearer fake-token"))
                .thenReturn(Optional.empty());

        StompHeaderAccessor accessor = createAccessor(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", "Bearer fake-token");

        assertThatThrownBy(() -> interceptor.preSend(toMessage(accessor), channel))
                .isInstanceOf(MessageDeliveryException.class)
                .hasMessageContaining("UNAUTHORIZED");
    }

    @Test
    @DisplayName("2b. Missing Authorization header on CONNECT is refused")
    void connect_missingToken_refused() {
        StompHeaderAccessor accessor = createAccessor(StompCommand.CONNECT);

        assertThatThrownBy(() -> interceptor.preSend(toMessage(accessor), channel))
                .isInstanceOf(MessageDeliveryException.class)
                .hasMessageContaining("UNAUTHORIZED");
    }

    // --- Scenario 3: Member of class A subscribes to room of class B -> Refused ---
    @Test
    @DisplayName("3. Member of class A subscribing to a room in class B is refused")
    void subscribe_memberOfClassA_toRoomInClassB_refused() {
        ChatRoomEntity roomB = mockRoom(classB);
        when(chatRoomRepository.findById(roomInClassB)).thenReturn(Optional.of(roomB));
        when(classMembershipChecker.isMember(classB, userId)).thenReturn(false);

        StompHeaderAccessor accessor = createAuthenticatedAccessor(StompCommand.SUBSCRIBE, "/topic/rooms/" + roomInClassB);

        assertThatThrownBy(() -> interceptor.preSend(toMessage(accessor), channel))
                .isInstanceOf(MessageDeliveryException.class)
                .hasMessageContaining("FORBIDDEN");
    }

    // --- Scenario 4: Pending student subscribes -> Refused ---
    @Test
    @DisplayName("4. Student with pending join request subscribing is refused")
    void subscribe_pendingStudent_refused() {
        ChatRoomEntity roomA = mockRoom(classA);
        when(chatRoomRepository.findById(roomInClassA)).thenReturn(Optional.of(roomA));
        // Pending students are not approved members
        when(classMembershipChecker.isMember(classA, userId)).thenReturn(false);

        StompHeaderAccessor accessor = createAuthenticatedAccessor(StompCommand.SUBSCRIBE, "/topic/rooms/" + roomInClassA);

        assertThatThrownBy(() -> interceptor.preSend(toMessage(accessor), channel))
                .isInstanceOf(MessageDeliveryException.class)
                .hasMessageContaining("FORBIDDEN");
    }

    // --- Scenario 5: Removed student subscribes -> Refused ---
    @Test
    @DisplayName("5. Student removed from class subscribing is refused")
    void subscribe_removedStudent_refused() {
        ChatRoomEntity roomA = mockRoom(classA);
        when(chatRoomRepository.findById(roomInClassA)).thenReturn(Optional.of(roomA));
        when(classMembershipChecker.isMember(classA, userId)).thenReturn(false);

        StompHeaderAccessor accessor = createAuthenticatedAccessor(StompCommand.SUBSCRIBE, "/topic/rooms/" + roomInClassA);

        assertThatThrownBy(() -> interceptor.preSend(toMessage(accessor), channel))
                .isInstanceOf(MessageDeliveryException.class)
                .hasMessageContaining("FORBIDDEN");
    }

    // --- Scenario 6: Member sends to room he doesn't belong to -> Refused ---
    @Test
    @DisplayName("6. Member sending to a room they do not belong to is refused")
    void send_toForeignRoom_refused() {
        ChatRoomEntity roomB = mockRoom(classB);
        when(currentUserProvider.resolveUserIdFromToken("Bearer valid-token")).thenReturn(Optional.of(userId));
        when(chatRoomRepository.findById(roomInClassB)).thenReturn(Optional.of(roomB));
        when(classMembershipChecker.isMember(classB, userId)).thenReturn(false);

        StompHeaderAccessor accessor = createAuthenticatedAccessor(StompCommand.SEND, "/app/rooms/" + roomInClassB + "/send");

        assertThatThrownBy(() -> interceptor.preSend(toMessage(accessor), channel))
                .isInstanceOf(MessageDeliveryException.class)
                .hasMessageContaining("FORBIDDEN");
    }

    // --- Important Design Decisions ---

    @Test
    @DisplayName("Design: Duplicate SUBSCRIBE to the same room on one session is silently dropped")
    void subscribe_duplicateRoomOnSameSession_ignored() {
        ChatRoomEntity roomA = mockRoom(classA);
        when(chatRoomRepository.findById(roomInClassA)).thenReturn(Optional.of(roomA));
        when(classMembershipChecker.isMember(classA, userId)).thenReturn(true);

        Map<String, Object> sharedSessionAttrs = new HashMap<>();
        sharedSessionAttrs.put("rafiq.ws.subscriptions", new ConcurrentHashMap<String, String>());

        StompHeaderAccessor firstSub = createAuthenticatedAccessor(StompCommand.SUBSCRIBE, "/topic/rooms/" + roomInClassA);
        firstSub.setSubscriptionId("sub-1");
        firstSub.setSessionAttributes(sharedSessionAttrs);

        StompHeaderAccessor secondSub = createAuthenticatedAccessor(StompCommand.SUBSCRIBE, "/topic/rooms/" + roomInClassA);
        secondSub.setSubscriptionId("sub-2");
        secondSub.setSessionAttributes(sharedSessionAttrs);

        assertThat(interceptor.preSend(toMessage(firstSub), channel)).isNotNull();
        assertThat(interceptor.preSend(toMessage(secondSub), channel)).isNull(); // dropped
    }

    @Test
    @DisplayName("Design: Subscribing to another user's private queue is refused")
    void subscribe_disallowedDestination_refused() {
        StompHeaderAccessor accessor = createAuthenticatedAccessor(StompCommand.SUBSCRIBE, "/user/other-user/queue/errors");

        assertThatThrownBy(() -> interceptor.preSend(toMessage(accessor), channel))
                .isInstanceOf(MessageDeliveryException.class)
                .hasMessageContaining("FORBIDDEN");
    }

    @Test
    @DisplayName("Design: Sidebar summary topic /topic/classes/{classId}/summary allowed for member, refused for outsider")
    void subscribe_classSummaryTopic_enforcesMembership() {
        when(classMembershipChecker.isMember(classA, userId)).thenReturn(true);
        when(classMembershipChecker.isMember(classB, userId)).thenReturn(false);

        StompHeaderAccessor allowed = createAuthenticatedAccessor(StompCommand.SUBSCRIBE, "/topic/classes/" + classA + "/summary");
        StompHeaderAccessor refused = createAuthenticatedAccessor(StompCommand.SUBSCRIBE, "/topic/classes/" + classB + "/summary");

        assertThat(interceptor.preSend(toMessage(allowed), channel)).isNotNull();
        assertThatThrownBy(() -> interceptor.preSend(toMessage(refused), channel))
                .isInstanceOf(MessageDeliveryException.class)
                .hasMessageContaining("FORBIDDEN");
    }

    @Test
    @DisplayName("Design: Token expired mid-connection rejects next SEND with TOKEN_EXPIRED")
    void send_whenTokenExpiredMidSession_refused() {
        when(currentUserProvider.resolveUserIdFromToken("Bearer valid-token")).thenReturn(Optional.empty());

        StompHeaderAccessor accessor = createAuthenticatedAccessor(StompCommand.SEND, "/app/rooms/" + roomInClassA + "/send");

        assertThatThrownBy(() -> interceptor.preSend(toMessage(accessor), channel))
                .isInstanceOf(MessageDeliveryException.class)
                .hasMessageContaining("TOKEN_EXPIRED");
    }

    // --- Helpers ---

    private ChatRoomEntity mockRoom(UUID classId) {
        ChatRoomEntity room = mock(ChatRoomEntity.class);
        when(room.getClassId()).thenReturn(classId);
        return room;
    }

    private StompHeaderAccessor createAccessor(StompCommand command) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setSessionId("test-session-1");
        accessor.setLeaveMutable(true);
        return accessor;
    }

    private StompHeaderAccessor createAuthenticatedAccessor(StompCommand command, String destination) {
        StompHeaderAccessor accessor = createAccessor(command);
        accessor.setDestination(destination);
        accessor.setUser(new StompPrincipal(userId));
        Map<String, Object> sessionAttrs = new HashMap<>();
        sessionAttrs.put(StompAuthChannelInterceptor.SESSION_TOKEN_KEY, "Bearer valid-token");
        sessionAttrs.put("rafiq.ws.subscriptions", new ConcurrentHashMap<String, String>());
        accessor.setSessionAttributes(sessionAttrs);
        return accessor;
    }

    private Message<byte[]> toMessage(StompHeaderAccessor accessor) {
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}