package com.example.rafiq.chat.port.adapter;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.chat.port.CurrentUserProvider;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

@Component
@Primary
public class SecurityCurrentUserProvider implements CurrentUserProvider {

    @Override
    public UUID getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof AuthenticatedAccount account) {
            return account.userId();
        }
        throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "User must be signed in to access chat");
    }

    @Override
    public Optional<UUID> resolveUserIdFromToken(String token) {
        // Auth module uses HTTP session cookies .
        // WebSocket authentication is handled via the HTTP handshake Principal.
        return Optional.empty();
    }
    @Override
    public Optional<UUID> resolveUserIdFromPrincipal(java.security.Principal principal) {
        if (principal instanceof Authentication auth
                && auth.isAuthenticated()
                && auth.getPrincipal() instanceof AuthenticatedAccount account) {
            return Optional.of(account.userId());
        }
        return Optional.empty();
    }

}
