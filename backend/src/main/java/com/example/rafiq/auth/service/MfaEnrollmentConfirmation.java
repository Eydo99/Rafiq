package com.example.rafiq.auth.service;

import java.util.List;
import java.util.Objects;

public record MfaEnrollmentConfirmation(AuthenticatedAccount account, List<String> recoveryCodes) {
  public MfaEnrollmentConfirmation {
    Objects.requireNonNull(account);
    recoveryCodes = List.copyOf(recoveryCodes);
  }
}
