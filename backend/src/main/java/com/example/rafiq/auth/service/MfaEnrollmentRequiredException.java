package com.example.rafiq.auth.service;

import java.util.Objects;
import java.util.UUID;

public class MfaEnrollmentRequiredException extends RuntimeException {

  private final UUID userId;

  public MfaEnrollmentRequiredException(UUID userId) {
    super("Multi-factor authentication enrollment is required");
    this.userId = Objects.requireNonNull(userId);
  }

  public UUID getUserId() {
    return userId;
  }
}
