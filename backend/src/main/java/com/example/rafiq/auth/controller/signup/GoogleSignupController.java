package com.example.rafiq.auth.controller.signup;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.google.GoogleSignupClaim;
import com.example.rafiq.auth.service.google.GoogleSignupFlow;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Instant;
import java.util.Optional;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GoogleSignupController {

  // google is an Optional<GoogleSignupFlow> because that service exists only when the google
  // profile is active.
  // With the profile off,the URL is null and the button stays disabled.
  private final Optional<GoogleSignupFlow> google;

  public GoogleSignupController(Optional<GoogleSignupFlow> google) {
    this.google = google;
  }

  @GetMapping("/api/auth/signup/google")
  public ResponseEntity<GoogleSignupDetails> details(HttpServletRequest request) {

    // where the Google button sends the browser
    URI authorizationUrl = google.map(GoogleSignupFlow::authorizationUrl).orElse(null);

    // email comes from the current browser session.Before the Google callback or after the claim
    // expires, it’s null.
    // After a successful callback for a new user, the frontend calls this endpoint from
    // /signup?google=continue
    // and uses the returned email to prefill the form.
    String email =
        google
            .flatMap(flow -> GoogleSignupClaim.read(request, Instant.now()))
            .map(GoogleSignupClaim::email)
            .orElse(null);

    // CacheControl.noStore() prevents browsers and proxies from storing the response since it can
    // contain a session-specific email
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(new GoogleSignupDetails(authorizationUrl, email));
  }

  @PostMapping("/api/auth/google/link")
  public ResponseEntity<Void> link(
      @AuthenticationPrincipal AuthenticatedAccount account, HttpServletRequest request) {

    if (account == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    // Read the Google claim from the same session
    var claim = GoogleSignupClaim.read(request, Instant.now());

    if (google.isEmpty()
        || claim.isEmpty()
        || !google.orElseThrow().linkExistingAccount(account.userId(), claim.orElseThrow())) {
      return ResponseEntity.badRequest().build();
    }

    // Clear the claim after saving the link.
    GoogleSignupClaim.clear(request);
    return ResponseEntity.noContent().build();
  }
}
