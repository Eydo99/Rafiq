package com.example.rafiq.chat.port.stub;

import com.example.rafiq.chat.port.CurrentUserProvider;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
@Component
@Profile("dev")
public class DevCurrentUserProvider implements CurrentUserProvider {

  private static final Map<String, UUID> DEV_TOKENS =
      Map.of(
          "dev-leader", DevSeedData.LEADER_ID,
          "dev-mod", DevSeedData.MODERATOR_ID,
          "dev-member1", DevSeedData.MEMBER_1_ID,
          "dev-member2", DevSeedData.MEMBER_2_ID,
          "dev-outsider", DevSeedData.OUTSIDER_ID);

    @Override
    public UUID getCurrentUserId() {
        var attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            HttpServletRequest request = servletAttributes.getRequest();
            String authHeader = request.getHeader("Authorization");
            if (authHeader == null || authHeader.isBlank()) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.UNAUTHORIZED,
                        "Missing Authorization header");
            }
            return resolveUserIdFromToken(authHeader)
                    .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                            org.springframework.http.HttpStatus.UNAUTHORIZED,
                            "Invalid dev token"));
        }
        // Fallback only for non-HTTP unit tests
        return DevSeedData.LEADER_ID;
    }

  @Override
  public Optional<UUID> resolveUserIdFromToken(String token) {
    if (token == null || token.isBlank()) {
      return Optional.empty();
    }
    String cleaned = token.startsWith("Bearer ") ? token.substring(7).trim() : token.trim();
    return Optional.ofNullable(DEV_TOKENS.get(cleaned));
  }
}
