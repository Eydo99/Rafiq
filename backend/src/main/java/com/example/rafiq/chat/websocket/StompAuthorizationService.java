package com.example.rafiq.chat.websocket;

import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import java.security.Principal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class StompAuthorizationService {
    public static final String SESSION_TOKEN_KEY = "rafiq.ws.authToken";
    private static final String AUTH_HEADER = "Authorization";
    private final CurrentUserProvider currentUserProvider;
    private final ClassMembershipChecker classMembershipChecker;
    private final ChatRoomRepository chatRoomRepository;



    public StompPrincipal authenticateConnect(StompHeaderAccessor accessor) {
        Optional<UUID> sessionUserId = currentUserProvider.resolveUserIdFromPrincipal(accessor.getUser());
        if (sessionUserId.isPresent()) {
            return new StompPrincipal(sessionUserId.get());
        }
        String authHeader = accessor.getFirstNativeHeader(AUTH_HEADER);
        if (authHeader == null || authHeader.isBlank()) {
            throw new MessageDeliveryException("UNAUTHORIZED: Missing Authorization header");
        }

        UUID userId = currentUserProvider.resolveUserIdFromToken(authHeader)
                .orElseThrow(() -> new MessageDeliveryException("UNAUTHORIZED: Invalid token"));
        if (accessor.getSessionAttributes() != null) {
            accessor.getSessionAttributes().put(SESSION_TOKEN_KEY, authHeader);
        }
        return new StompPrincipal(userId);
    }

    public UUID requireAuthenticatedUserId(StompHeaderAccessor accessor) {
        Principal principal = accessor.getUser();
        if (principal instanceof StompPrincipal stompPrincipal) {
            return stompPrincipal.userId();
        }
        throw new MessageDeliveryException("UNAUTHORIZED");
    }

    public void revalidateTokenIfPresent(StompHeaderAccessor accessor) {
        Map<String, Object> attrs = accessor.getSessionAttributes();
        if (attrs != null && attrs.get(SESSION_TOKEN_KEY) instanceof String token) {
            currentUserProvider.resolveUserIdFromToken(token)
                    .orElseThrow(() -> new MessageDeliveryException("TOKEN_EXPIRED: Session token is no longer valid"));
        }
    }

    public void verifyClassMembership(UUID classId, UUID userId, String action) {
        if (!classMembershipChecker.isMember(classId, userId)) {
            log.warn("STOMP {} rejected: user {} is not a member of class {}", action, userId, classId);
            throw new MessageDeliveryException("FORBIDDEN");
        }
    }

    public void verifyRoomMembership(UUID roomId, UUID userId, String action) {
        ChatRoomEntity room = chatRoomRepository.findById(roomId)
                .orElseThrow(() -> {
                    log.warn("STOMP {} rejected: room {} not found", action, roomId);
                    return new MessageDeliveryException("NOT_FOUND");
                });
        verifyClassMembership(room.getClassId(), userId, action);
    }
}
