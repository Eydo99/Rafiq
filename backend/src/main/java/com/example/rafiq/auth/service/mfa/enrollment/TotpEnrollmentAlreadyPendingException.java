package com.example.rafiq.auth.service.mfa.enrollment;

public class TotpEnrollmentAlreadyPendingException extends RuntimeException {
  public TotpEnrollmentAlreadyPendingException(String message) {
    super(message);
  }
}
