package com.example.rafiq.auth.service.mfa.enrollment;

public class TotpEnrollmentNotFoundException extends RuntimeException {
  public TotpEnrollmentNotFoundException() {
    super("No pending TOTP enrollment was found");
  }

  public TotpEnrollmentNotFoundException(String message) {
    super(message);
  }
}
