package com.example.rafiq.auth.service;

public class TotpEnrollmentAlreadyPendingException extends RuntimeException {
  public TotpEnrollmentAlreadyPendingException(String message) {
    super(message);
  }
}
