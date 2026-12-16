package com.example.rafiq.auth.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "pending_signup")
public class PendingSignupEntity {

  private static final int MAX_FAILED_ATTEMPTS = 5;

  @Id private UUID id;

  @Column(name = "original_email", nullable = false, length = 254)
  private String originalEmail;

  @Column(name = "canonical_email", nullable = false, length = 254)
  private String canonicalEmail;

  @Column(name = "username", nullable = false, length = 30)
  private String username;

  @Column(name = "password_hash", nullable = false, length = 255)
  private String passwordHash;

  @Column(name = "otp_verifier", nullable = false)
  private byte[] otpVerifier;

  @Column(name = "otp_expires_at", nullable = false)
  private Instant otpExpiresAt;

  @Column(name = "failed_attempts", nullable = false)
  private int failedAttempts;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "google_subject", length = 255)
  private String googleSubject;

  @Column(name = "google_claim_expires_at")
  private Instant googleClaimExpiresAt;

  public void attachGoogleClaim(String subject, Instant expiresAt) {
    googleSubject = Objects.requireNonNull(subject);
    googleClaimExpiresAt = Objects.requireNonNull(expiresAt);
  }

  public String activeGoogleSubject(Instant now) {
    return googleClaimExpiresAt != null && now.isBefore(googleClaimExpiresAt)
        ? googleSubject
        : null;
  }

  protected PendingSignupEntity() {}

  public PendingSignupEntity(
      UUID id,
      String originalEmail,
      String canonicalEmail,
      String username,
      String passwordHash,
      byte[] otpVerifier,
      Instant otpExpiresAt,
      Instant createdAt) {
    this.id = id;
    this.originalEmail = Objects.requireNonNull(originalEmail);
    this.canonicalEmail = Objects.requireNonNull(canonicalEmail);
    this.username = Objects.requireNonNull(username);
    this.passwordHash = Objects.requireNonNull(passwordHash);
    this.otpVerifier = Objects.requireNonNull(otpVerifier).clone();
    this.otpExpiresAt = Objects.requireNonNull(otpExpiresAt);
    this.createdAt = Objects.requireNonNull(createdAt);
  }

  public UUID getId() {
    return id;
  }

  public String getOriginalEmail() {
    return originalEmail;
  }

  public String getCanonicalEmail() {
    return canonicalEmail;
  }

  public String getUsername() {
    return username;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public byte[] getOtpVerifier() {
    return otpVerifier.clone();
  }

  public Instant getOtpExpiresAt() {
    return otpExpiresAt;
  }

  public int getFailedAttempts() {
    return failedAttempts;
  }

  public boolean hasAttemptsRemaining() {
    return failedAttempts < MAX_FAILED_ATTEMPTS;
  }

  public void recordFailedAttempt() {
    if (hasAttemptsRemaining()) {
      failedAttempts++;
    }
  }

  public void replaceOtp(byte[] verifier, Instant expiresAt) {
    otpVerifier = Objects.requireNonNull(verifier).clone();
    otpExpiresAt = Objects.requireNonNull(expiresAt);
    failedAttempts = 0;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
