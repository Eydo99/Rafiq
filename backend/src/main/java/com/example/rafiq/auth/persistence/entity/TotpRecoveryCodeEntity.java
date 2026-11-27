package com.example.rafiq.auth.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "user_totp_recovery_code")
public class TotpRecoveryCodeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "user_id", nullable = false)
  private UUID userId;

  @Column(name = "code_hash", nullable = false, length = 32)
  private byte[] codeHash;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "used_at")
  private Instant usedAt;

  protected TotpRecoveryCodeEntity() {}

  public TotpRecoveryCodeEntity(UUID userId, byte[] codeHash) {
    this.userId = Objects.requireNonNull(userId);
    this.codeHash = Objects.requireNonNull(codeHash).clone();
  }

  @PrePersist
  void initializeCreatedAt() {
    if (createdAt == null) {
      createdAt = Instant.now();
    }
  }

  public UUID getId() {
    return id;
  }

  public UUID getUserId() {
    return userId;
  }

  public byte[] getCodeHash() {
    return codeHash.clone();
  }

  public Instant getUsedAt() {
    return usedAt;
  }
}
