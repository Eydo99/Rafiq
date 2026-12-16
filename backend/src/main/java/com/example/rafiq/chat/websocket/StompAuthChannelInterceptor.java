package com.example.rafiq.chat.websocket;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private final StompAuthorizationService authorizationService;
    private final StompDestinationParser destinationParser;
    private final StompSessionSubscriptionTracker subscriptionTracker;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        switch (accessor.getCommand()) {
            case CONNECT -> {
                StompPrincipal principal = authorizationService.authenticateConnect(accessor);
                accessor.setUser(principal);
                subscriptionTracker.init(accessor);
            }
            case SUBSCRIBE -> {
                if (!handleSubscribe(accessor)) {
                    return null; // Drop duplicate subscription
                }
            }
            case UNSUBSCRIBE -> subscriptionTracker.unregister(accessor);
            case SEND -> handleSend(accessor);
            default -> {
                // Allow DISCONNECT, HEARTBEAT, etc.
            }
        }
        return message;
    }

    private boolean handleSubscribe(StompHeaderAccessor accessor) {
        UUID userId = authorizationService.requireAuthenticatedUserId(accessor);
        String destination = accessor.getDestination();
        StompDestinationParser.SubscribeTarget target = destinationParser.parseSubscribeDestination(destination);

        switch (target.type()) {
            case USER_ERRORS -> {
                return true;
            }
            case ROOM_TOPIC -> authorizationService.verifyRoomMembership(target.targetId(), userId, "SUBSCRIBE");
            case CLASS_SUMMARY -> authorizationService.verifyClassMembership(target.targetId(), userId, "SUBSCRIBE");
        }

        return subscriptionTracker.register(accessor, destination, userId);
    }

    private void handleSend(StompHeaderAccessor accessor) {
        UUID userId = authorizationService.requireAuthenticatedUserId(accessor);
        authorizationService.revalidateTokenIfPresent(accessor);

        UUID roomId = destinationParser.parseSendRoomId(accessor.getDestination());
        authorizationService.verifyRoomMembership(roomId, userId, "SEND");
    }
}
