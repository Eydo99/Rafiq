package com.example.rafiq.auth.persistence.entity;

import com.example.rafiq.auth.persistence.model.TotpFactorStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "user_totp_factor")
public class TotpFactorEntity {

  @Id
  @Column(name = "user_id", nullable = false)
  private UUID userId;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @MapsId
  @JoinColumn(name = "user_id", nullable = false)
  private ApplicationUserEntity applicationUser;

  @Column(name = "secret_ciphertext", nullable = false)
  private byte[] encryptedSecretCypherText;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", length = 16, nullable = false)
  private TotpFactorStatus status;

  @Column(name = "last_used_step")
  private Long lastUsedStep;

  @Column(name = "replacement_secret_ciphertext")
  private byte[] replacementSecretCipherText;

  @Column(name = "replacement_expires_at")
  private Instant replacementExpiresAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @PrePersist
  public void initializeCreatedAt() {
    if (createdAt == null) {
      createdAt = Instant.now();
    }
  }

  @Column(name = "pending_expires_at")
  private Instant pendingExpiresAt;

  @Column(name = "activated_at")
  private Instant activatedAt;

  protected TotpFactorEntity() {}

  public TotpFactorEntity(
      ApplicationUserEntity applicationUser,
      byte[] encryptedSecretCipherText,
      Instant pendingExpiresAt) {
    this.applicationUser = Objects.requireNonNull(applicationUser);
    this.encryptedSecretCypherText = Objects.requireNonNull(encryptedSecretCipherText).clone();
    this.pendingExpiresAt = Objects.requireNonNull(pendingExpiresAt);
    this.status = TotpFactorStatus.PENDING;
  }

  // activate the factor after the service has verified the user’s TOTP code
  public void activate(Instant now) {
    Objects.requireNonNull(now);

    if (status != TotpFactorStatus.PENDING) {
      throw new IllegalStateException("Only a pending TOTP factor can be activated");
    }

    if (pendingExpiresAt == null || !now.isBefore(pendingExpiresAt)) {
      throw new IllegalStateException("TOTP enrollment has expired");
    }

    status = TotpFactorStatus.ACTIVE;
    activatedAt = now;
    pendingExpiresAt = null;
  }

  public byte[] getEncryptedSecretCypherText() {
    return encryptedSecretCypherText.clone();
  }

  public TotpFactorStatus getStatus() {
    return status;
  }

  public Instant getPendingExpiresAt() {
    return pendingExpiresAt;
  }

  public void beginReplacement(byte[] encryptedReplacementSecret, Instant expiresAt, Instant now) {
    Objects.requireNonNull(encryptedReplacementSecret);
    Objects.requireNonNull(expiresAt);
    Objects.requireNonNull(now);

    if (status != TotpFactorStatus.ACTIVE) {
      throw new IllegalStateException("Only an active TOTP factor can be replaced");
    }
    if (!now.isBefore(expiresAt)) {
      throw new IllegalArgumentException("Replacement expiry must be in the future");
    }
    if (replacementSecretCipherText != null && now.isBefore(replacementExpiresAt)) {
      throw new IllegalStateException("A TOTP replacement is already pending");
    }

    replacementSecretCipherText = encryptedReplacementSecret.clone();
    replacementExpiresAt = expiresAt;
  }

  public byte[] getReplacementSecretCipherText() {
    if (replacementSecretCipherText == null) {
      throw new IllegalStateException("No TOTP replacement is pending");
    }
    return replacementSecretCipherText.clone();
  }

  public void confirmReplacement(Instant now, long confirmedTimeStep) {
    Objects.requireNonNull(now);

    if (status != TotpFactorStatus.ACTIVE || replacementSecretCipherText == null) {
      throw new IllegalStateException("No active TOTP replacement is pending");
    }
    if (replacementExpiresAt == null || !now.isBefore(replacementExpiresAt)) {
      throw new IllegalStateException("TOTP replacement has expired");
    }

    encryptedSecretCypherText = replacementSecretCipherText.clone();
    replacementSecretCipherText = null;
    replacementExpiresAt = null;
    activatedAt = now;
    lastUsedStep = confirmedTimeStep;
  }

  public Instant getReplacementExpiresAt() {
    return replacementExpiresAt;
  }
}

/*
The user starts setup while signed in. The server checks that the user is authenticated and has recently proved who they are. This prevents someone who merely got hold of an open session from adding their own authenticator.

The server creates a secret and saves a pending factor. The secret is the shared key that lets the server and authenticator app generate matching codes. The server encrypts it before storing it, and marks the row PENDING with a 10-minute expiry. The TOTP secret must be encrypted because the server needs to recover it to check future codes; it can’t just store a hash. OWASP MFA guidance

The user adds the secret to an authenticator app. The server returns a QR code or manual setup key for this setup only. The app uses that secret to generate a six-digit code that changes every 30 seconds. Treat the QR/setup value as secret data: don’t log it. RFC 6238

The user proves setup worked. They enter the app’s current code. The server decrypts the pending secret and checks whether the code matches. If it does, the server changes the factor to ACTIVE, sets activated_at, and clears pending_expires_at. An invalid or expired setup must not activate MFA.

The server stops revealing the secret. After activation, the server must never return the secret or setup QR again. Users can then use the authenticator at login; enforcing that login challenge is the next task, SCRUM-73.
 */
