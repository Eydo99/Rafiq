package com.example.rafiq.chat.port;

import java.util.Optional;
import java.util.UUID;

public interface CurrentUserProvider {
  /**
   * Returns the UUID of the currently authenticated user in the active HTTP request context.
   *
   * @return the current user's ID
   * @throws IllegalStateException if no authenticated user is present
   */
  UUID getCurrentUserId();

  /**
   * Validates a bearer/session token (used during WebSocket STOMP CONNECT) and resolves it to a
   * user ID.
   *
   * @param token the raw authentication token
   * @return the user's ID if the token is valid, or empty if invalid/expired
   */
  Optional<UUID> resolveUserIdFromToken(String token);
    default Optional<UUID> resolveUserIdFromPrincipal(java.security.Principal principal) {
        return Optional.empty();
    }

}
