package com.example.rafiq.auth.service.mfa.challenge;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class PendingMfaEnrollmentChallenge {

  public static final String SESSION_ATTRIBUTE = "PENDING_MFA_ENROLLMENT_CHALLENGE";

  // The Rafiq account that passed the first sign-in step.
  private final UUID userId;

  //	The deadline for using the enrollment challenge.
  private final Instant expiresAt;

  // Whether Google completed the first sign-in step.
  private final boolean googleVerified;

  public PendingMfaEnrollmentChallenge(UUID userId, Instant expiresAt) {
    this(userId, expiresAt, false);
  }

  public PendingMfaEnrollmentChallenge(UUID userId, Instant expiresAt, boolean googleVerified) {
    this.userId = Objects.requireNonNull(userId);
    this.expiresAt = Objects.requireNonNull(expiresAt);
    this.googleVerified = googleVerified;
  }

  public UUID getUserId() {
    return userId;
  }

  public boolean isGoogleVerified() {
    return googleVerified;
  }

  public boolean isExpired(Instant now) {
    return !now.isBefore(expiresAt);
  }
}
