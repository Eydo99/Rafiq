package com.example.rafiq.chat.websocket;


import com.example.rafiq.chat.port.CurrentUserProvider;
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

import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    public static final String SESSION_TOKEN_KEY = "rafiq.ws.authToken";
    private static final String AUTH_HEADER = "Authorization";

    private final CurrentUserProvider currentUserProvider;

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
            // Task 3: Verify destination & class membership
        } else if (StompCommand.SEND.equals(command)) {
            // Task 3: Re-verify token expiry & class membership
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

        // Attach the authenticated user to this WebSocket session
        accessor.setUser(new StompPrincipal(userId));

        // Store token in session attributes so Task 3 can re-check expiry on SEND (Scenario 5.4)
        Map<String, Object> sessionAttributes = accessor.getSessionAttributes();
        if (sessionAttributes != null) {
            sessionAttributes.put(SESSION_TOKEN_KEY, rawAuthHeader);
        }

        log.debug("STOMP CONNECT accepted for userId={} (sessionId={})",
                userId, accessor.getSessionId());
    }
}