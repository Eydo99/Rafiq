package com.example.rafiq.auth.service.mfa.challenge;

import java.util.Objects;
import java.util.UUID;

public class MfaChallengeRequiredException extends RuntimeException {

  private final UUID userId;

  public MfaChallengeRequiredException(UUID userId) {
    super("A second authentication factor is required");
    this.userId = Objects.requireNonNull(userId);
  }

  public UUID getUserId() {
    return userId;
  }
}
