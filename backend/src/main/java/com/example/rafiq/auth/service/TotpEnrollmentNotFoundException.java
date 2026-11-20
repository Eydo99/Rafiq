package com.example.rafiq.auth.service;

public class TotpEnrollmentNotFoundException extends RuntimeException {
  public TotpEnrollmentNotFoundException() {
    super("No pending TOTP enrollment was found");
  }

  public TotpEnrollmentNotFoundException(String message) {
    super(message);
  }
}
