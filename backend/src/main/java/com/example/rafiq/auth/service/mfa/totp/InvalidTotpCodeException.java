package com.example.rafiq.auth.service.mfa.totp;

public class InvalidTotpCodeException extends RuntimeException {
  public InvalidTotpCodeException(String message) {
    super(message);
  }
}
