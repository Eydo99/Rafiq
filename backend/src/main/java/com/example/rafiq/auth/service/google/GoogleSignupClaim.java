package com.example.rafiq.auth.service.google;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

// carry the result of Google verification from the callback to the regular signup form.
// email is the address Google verified.Rafiq uses it to prefill the form and check that the
// submitted email matches.
// subject is Google’s stable account identifier.Rafiq uses it when linking the new account after
// OTP verification.
// expiresAt is the deadline for using the claim.
public record GoogleSignupClaim(String email, String subject, Instant expiresAt) {

  private static final String SESSION_ATTRIBUTE = GoogleSignupClaim.class.getName();

  // puts the claim in the server-side HTTP session.
  static void store(HttpServletRequest request, GoogleSignupClaim claim) {
    request.getSession().setAttribute(SESSION_ATTRIBUTE, claim);
  }

  // removes an earlier claim when a Google callback is handled.
  static void clear(HttpServletRequest request) {
    var session = request.getSession(false);
    if (session != null) session.removeAttribute(SESSION_ATTRIBUTE);
  }

  // retrieve the claim  from  the same server-size session and removes it if it has expired.
  public static Optional<GoogleSignupClaim> read(HttpServletRequest request, Instant now) {
    var session = request.getSession(false);
    if (session != null
        && session.getAttribute(SESSION_ATTRIBUTE) instanceof GoogleSignupClaim claim) {
      if (now.isBefore(claim.expiresAt())) return Optional.of(claim);
      session.removeAttribute(SESSION_ATTRIBUTE);
    }
    return Optional.empty();
  }

  public boolean matches(String canonicalEmail, Instant now) {
    return now.isBefore(expiresAt) && email.toLowerCase(Locale.ROOT).equals(canonicalEmail);
  }
}
