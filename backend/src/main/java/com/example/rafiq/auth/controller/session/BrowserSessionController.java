package com.example.rafiq.auth.controller.session;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class BrowserSessionController {
  @GetMapping("/csrf")
  public ResponseEntity<CsrfResponse> csrf(CsrfToken token) {
    return privateResponse(new CsrfResponse(token.getHeaderName(), token.getToken()));
  }

  @GetMapping("/session")
  public ResponseEntity<SessionResponse> session(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    if (account == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    return privateResponse(
        new SessionResponse(account.userId(), account.username(), account.roleCodes()));
  }

  private static <T> ResponseEntity<T> privateResponse(T response) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate()).body(response);
  }

  public record CsrfResponse(String headerName, String token) {}

  public record SessionResponse(UUID userId, String username, Set<String> roleCodes) {}
}
