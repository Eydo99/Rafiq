package com.example.rafiq.auth.service;

public class TotpEnrollmentExpiredException extends RuntimeException {
  public TotpEnrollmentExpiredException(String message) {
    super(message);
  }
}
