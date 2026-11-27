package com.example.rafiq.auth.service.mfa.enrollment;

public class TotpEnrollmentExpiredException extends RuntimeException {
  public TotpEnrollmentExpiredException(String message) {
    super(message);
  }
}
