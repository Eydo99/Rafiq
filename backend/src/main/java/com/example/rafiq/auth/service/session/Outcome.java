package com.example.rafiq.auth.service.session;

public enum Outcome {
  AUTHENTICATED,
  MFA_REQUIRED,
  MFA_ENROLLMENT_REQUIRED
}
