package com.example.rafiq.auth.service.mfa.challenge;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class PendingMfaEnrollmentChallenge {

  public static final String SESSION_ATTRIBUTE = "PENDING_MFA_ENROLLMENT_CHALLENGE";

  private final UUID userId;
  private final Instant expiresAt;

  public PendingMfaEnrollmentChallenge(UUID userId, Instant expiresAt) {
    this.userId = Objects.requireNonNull(userId);
    this.expiresAt = Objects.requireNonNull(expiresAt);
  }

  public UUID getUserId() {
    return userId;
  }

  public boolean isExpired(Instant now) {
    return !now.isBefore(expiresAt);
  }
}
