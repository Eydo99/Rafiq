package com.example.rafiq.auth.service;

public class TotpAlreadyEnabledException extends RuntimeException {
  public TotpAlreadyEnabledException(String message) {
    super(message);
  }
}
