package com.example.rafiq.chat.websocket;

import java.security.Principal;
import java.util.UUID;

/**
 * Represents the authenticated user attached to a STOMP WebSocket session.
 */
public record StompPrincipal(UUID userId) implements Principal {

    @Override
    public String getName() {
        return userId.toString();
    }
}