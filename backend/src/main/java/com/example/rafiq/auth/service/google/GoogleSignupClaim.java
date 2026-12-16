package com.example.rafiq.auth.service.google;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

// carry the result of Google verification from the callback to the regular signup form.
// email is the address Google verified.Rafiq uses it to prefill the form and check that the
// submitted email matches.
// subject is Google’s stable account identifier.Rafiq uses it when linking the new account after
// OTP verification.
// expiresAt is the deadline for using the claim.
// existingAccountId identifies the Rafiq account eligible for linking. For new signup, it’s null.
// localSignInCompleted starts as false. It becomes true only after the matching Rafiq account
// completes password sign-in and any required MFA.
public record GoogleSignupClaim(
    String email,
    String subject,
    Instant expiresAt,
    UUID existingAccountId,
    boolean localSignInCompleted) {

  public GoogleSignupClaim(String email, String subject, Instant expiresAt) {
    this(email, subject, expiresAt, null, false);
  }

  private static final String SESSION_ATTRIBUTE = GoogleSignupClaim.class.getName();

  // puts the claim in the server-side HTTP session.
  static void store(HttpServletRequest request, GoogleSignupClaim claim) {
    request.getSession().setAttribute(SESSION_ATTRIBUTE, claim);
  }

  // removes an earlier claim when a Google callback is handled.
  public static void clear(HttpServletRequest request) {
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
    return existingAccountId == null && matchesEmail(canonicalEmail, now);
  }

  public boolean permitsLink(UUID userId, String canonicalEmail, Instant now) {
    return localSignInCompleted
        && userId.equals(existingAccountId)
        && matchesEmail(canonicalEmail, now);
  }

  // read the current claim,checks that it’s still valid and belongs to the account that just signed
  // in then stores an updated claim with localSignInCompleted=true.
  public static void confirmLocalSignIn(HttpServletRequest request, UUID userId, Instant now) {
    read(request, now)
        .filter(claim -> userId.equals(claim.existingAccountId()))
        .ifPresent(
            claim ->
                store(
                    request,
                    new GoogleSignupClaim(
                        claim.email(), claim.subject(), claim.expiresAt(), userId, true)));
  }

  private boolean matchesEmail(String canonicalEmail, Instant now) {
    return now.isBefore(expiresAt) && email.toLowerCase(Locale.ROOT).equals(canonicalEmail);
  }
}
