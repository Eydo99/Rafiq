package com.example.rafiq.auth.service;

public class InvalidTotpCodeException extends RuntimeException {
  public InvalidTotpCodeException(String message) {
    super(message);
  }
}
