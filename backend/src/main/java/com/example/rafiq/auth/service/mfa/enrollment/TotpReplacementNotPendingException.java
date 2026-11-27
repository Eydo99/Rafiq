package com.example.rafiq.auth.service.mfa.enrollment;

public class TotpReplacementNotPendingException extends RuntimeException {
  public TotpReplacementNotPendingException() {
    super("No pending TOTP replacement was found");
  }
}
