package com.example.rafiq.auth.service.mfa.enrollment;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import java.util.List;
import java.util.Objects;

public record MfaEnrollmentConfirmation(AuthenticatedAccount account, List<String> recoveryCodes) {
  public MfaEnrollmentConfirmation {
    Objects.requireNonNull(account);
    recoveryCodes = List.copyOf(recoveryCodes);
  }
}
