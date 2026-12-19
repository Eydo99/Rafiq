package com.example.rafiq.auth.service.account;

public class InvalidCredentialException extends RuntimeException {
  public InvalidCredentialException() {
    super("Email or password are not correct");
  }
}
