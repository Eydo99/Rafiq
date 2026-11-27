package com.example.rafiq.auth.service.account;

public class UsernameAlreadyTakenException extends RuntimeException {
  public UsernameAlreadyTakenException() {
    super("Username is unavailable");
  }
}
