package com.example.rafiq.auth.service;

public class TotpReplacementNotPendingException extends RuntimeException {
  public TotpReplacementNotPendingException() {
    super("No pending TOTP replacement was found");
  }
}
