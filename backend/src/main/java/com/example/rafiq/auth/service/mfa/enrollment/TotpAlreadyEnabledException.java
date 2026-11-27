package com.example.rafiq.auth.service.mfa.enrollment;

public class TotpAlreadyEnabledException extends RuntimeException {
  public TotpAlreadyEnabledException(String message) {
    super(message);
  }
}
