package com.example.rafiq.chat.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "chat_mutes")
public class ChatMuteEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "class_id", nullable = false)
  private UUID classId;

  @Column(name = "user_id", nullable = false)
  private UUID userId;

  @Column(name = "muted_by", nullable = false)
  private UUID mutedBy;

  @Column(columnDefinition = "text")
  private String reason;

  @Column(name = "expires_at")
  private Instant expiresAt;

  @Column(name = "lifted_at")
  private Instant liftedAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  public ChatMuteEntity() {}

  @PrePersist
  void initializeCreatedAt() {
    if (createdAt == null) {
      createdAt = Instant.now();
    }
  }

  public UUID getId() {
    return id;
  }

  public UUID getClassId() {
    return classId;
  }

  public void setClassId(UUID classId) {
    this.classId = classId;
  }

  public UUID getUserId() {
    return userId;
  }

  public void setUserId(UUID userId) {
    this.userId = userId;
  }

  public UUID getMutedBy() {
    return mutedBy;
  }

  public void setMutedBy(UUID mutedBy) {
    this.mutedBy = mutedBy;
  }

  public String getReason() {
    return reason;
  }

  public void setReason(String reason) {
    this.reason = reason;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public void setExpiresAt(Instant expiresAt) {
    this.expiresAt = expiresAt;
  }

  public Instant getLiftedAt() {
    return liftedAt;
  }

  public void setLiftedAt(Instant liftedAt) {
    this.liftedAt = liftedAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
