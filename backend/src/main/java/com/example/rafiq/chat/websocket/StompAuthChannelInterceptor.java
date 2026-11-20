package com.example.rafiq.chat.websocket;


import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    public static final String SESSION_TOKEN_KEY = "rafiq.ws.authToken";
    private static final String SESSION_SUBSCRIPTIONS_KEY = "rafiq.ws.subscriptions";
    private static final String AUTH_HEADER = "Authorization";
    private static final String USER_ERRORS_DESTINATION = "/user/queue/errors";

    private static final Pattern ROOM_TOPIC_PATTERN =
            Pattern.compile("^/topic/rooms/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})$");

    private static final Pattern CLASS_SUMMARY_TOPIC_PATTERN =
            Pattern.compile("^/topic/classes/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})/summary$");

    private static final Pattern ROOM_SEND_PATTERN =
            Pattern.compile("^/app/rooms/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})/send$");

    private final CurrentUserProvider currentUserProvider;
    private final ClassMembershipChecker classMembershipChecker;
    private final ChatRoomRepository chatRoomRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();

        if (StompCommand.CONNECT.equals(command)) {
            handleConnect(accessor);
        } else if (StompCommand.SUBSCRIBE.equals(command)) {
            boolean allow = handleSubscribe(accessor);
            if (!allow) {
                return null; // Silently drop duplicate subscription
            }
        } else if (StompCommand.UNSUBSCRIBE.equals(command)) {
            handleUnsubscribe(accessor);
        } else if (StompCommand.SEND.equals(command)) {
            handleSend(accessor);
        }

        return message;
    }

    private void handleConnect(StompHeaderAccessor accessor) {
        String rawAuthHeader = accessor.getFirstNativeHeader(AUTH_HEADER);

        if (rawAuthHeader == null || rawAuthHeader.isBlank()) {
            log.warn("STOMP CONNECT rejected: missing Authorization header (sessionId={})",
                    accessor.getSessionId());
            throw new MessageDeliveryException("UNAUTHORIZED");
        }

        UUID userId = currentUserProvider.resolveUserIdFromToken(rawAuthHeader)
                .orElseThrow(() -> {
                    log.warn("STOMP CONNECT rejected: invalid or expired token (sessionId={})",
                            accessor.getSessionId());
                    return new MessageDeliveryException("UNAUTHORIZED");
                });

        accessor.setUser(new StompPrincipal(userId));

        Map<String, Object> sessionAttributes = accessor.getSessionAttributes();
        if (sessionAttributes != null) {
            sessionAttributes.put(SESSION_TOKEN_KEY, rawAuthHeader);
            sessionAttributes.put(SESSION_SUBSCRIPTIONS_KEY, new ConcurrentHashMap<String, String>());
        }

        log.debug("STOMP CONNECT accepted for userId={} (sessionId={})",
                userId, accessor.getSessionId());
    }

    private boolean handleSubscribe(StompHeaderAccessor accessor) {
        UUID userId = requireUserId(accessor);
        String destination = accessor.getDestination();

        if (destination == null) {
            throw new MessageDeliveryException("FORBIDDEN");
        }

        // 1. Allow personal error queue
        if (USER_ERRORS_DESTINATION.equals(destination)) {
            return true;
        }

        // 2. Check /topic/rooms/{roomId} OR /topic/classes/{classId}/summary
        Matcher roomMatcher = ROOM_TOPIC_PATTERN.matcher(destination);
        Matcher classSummaryMatcher = CLASS_SUMMARY_TOPIC_PATTERN.matcher(destination);

        if (roomMatcher.matches()) {
            UUID roomId = UUID.fromString(roomMatcher.group(1));
            verifyRoomMembership(roomId, userId, "SUBSCRIBE");
        } else if (classSummaryMatcher.matches()) {
            UUID classId = UUID.fromString(classSummaryMatcher.group(1));
            if (!classMembershipChecker.isMember(classId, userId)) {
                log.warn("STOMP SUBSCRIBE rejected: user {} is not a member of class {}", userId, classId);
                throw new MessageDeliveryException("FORBIDDEN");
            }
        } else {
            log.warn("STOMP SUBSCRIBE rejected: disallowed destination '{}'", destination);
            throw new MessageDeliveryException("FORBIDDEN");
        }

        // 3. Prevent duplicate subscription to the same destination on the same session
        Map<String, String> activeSubs = getSessionSubscriptions(accessor);
        if (activeSubs != null) {
            if (activeSubs.containsValue(destination)) {
                log.debug("Ignoring duplicate SUBSCRIBE to '{}' for userId={} (sessionId={})",
                        destination, userId, accessor.getSessionId());
                return false;
            }
            String subId = accessor.getSubscriptionId();
            if (subId != null) {
                activeSubs.put(subId, destination);
            }
        }

        return true;
    }

    private void handleUnsubscribe(StompHeaderAccessor accessor) {
        Map<String, String> activeSubs = getSessionSubscriptions(accessor);
        String subId = accessor.getSubscriptionId();
        if (activeSubs != null && subId != null) {
            activeSubs.remove(subId);
        }
    }

    private void handleSend(StompHeaderAccessor accessor) {
        UUID userId = requireUserId(accessor);

        // Re-check token expiry on every SEND
        Map<String, Object> sessionAttributes = accessor.getSessionAttributes();
        String storedToken = sessionAttributes != null
                ? (String) sessionAttributes.get(SESSION_TOKEN_KEY)
                : null;

        if (storedToken == null || currentUserProvider.resolveUserIdFromToken(storedToken).isEmpty()) {
            log.warn("STOMP SEND rejected: token expired for userId={} (sessionId={})",
                    userId, accessor.getSessionId());
            throw new MessageDeliveryException("TOKEN_EXPIRED");
        }

        String destination = accessor.getDestination();
        if (destination == null) {
            throw new MessageDeliveryException("FORBIDDEN");
        }

        UUID roomId = extractRoomId(ROOM_SEND_PATTERN, destination);
        verifyRoomMembership(roomId, userId, "SEND");
    }

    private UUID requireUserId(StompHeaderAccessor accessor) {
        Principal principal = accessor.getUser();
        if (principal instanceof StompPrincipal stompPrincipal) {
            return stompPrincipal.userId();
        }
        throw new MessageDeliveryException("UNAUTHORIZED");
    }

    private UUID extractRoomId(Pattern pattern, String destination) {
        Matcher matcher = pattern.matcher(destination);
        if (!matcher.matches()) {
            log.warn("STOMP frame rejected: disallowed destination '{}'", destination);
            throw new MessageDeliveryException("FORBIDDEN");
        }
        return UUID.fromString(matcher.group(1));
    }

    private void verifyRoomMembership(UUID roomId, UUID userId, String action) {
        ChatRoomEntity room = chatRoomRepository.findById(roomId)
                .orElseThrow(() -> {
                    log.warn("STOMP {} rejected: room {} not found", action, roomId);
                    return new MessageDeliveryException("NOT_FOUND");
                });

        if (!classMembershipChecker.isMember(room.getClassId(), userId)) {
            log.warn("STOMP {} rejected: user {} is not a member of class {}",
                    action, userId, room.getClassId());
            throw new MessageDeliveryException("FORBIDDEN");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> getSessionSubscriptions(StompHeaderAccessor accessor) {
        Map<String, Object> sessionAttributes = accessor.getSessionAttributes();
        if (sessionAttributes == null) {
            return null;
        }
        return (Map<String, String>) sessionAttributes.get(SESSION_SUBSCRIPTIONS_KEY);
    }
}