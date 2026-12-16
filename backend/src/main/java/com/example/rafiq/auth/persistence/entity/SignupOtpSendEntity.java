package com.example.rafiq.auth.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "signup_otp_send")
public class SignupOtpSendEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "canonical_email", nullable = false, length = 254, updatable = false)
  private String canonicalEmail;

  @Column(name = "sent_at", nullable = false, updatable = false)
  private Instant sentAt;

  @Column(name = "is_resend", nullable = false, updatable = false)
  private boolean resend;

  protected SignupOtpSendEntity() {}

  public SignupOtpSendEntity(String canonicalEmail, Instant sentAt, boolean resend) {
    this.canonicalEmail = Objects.requireNonNull(canonicalEmail);
    this.sentAt = Objects.requireNonNull(sentAt);
    this.resend = resend;
  }

  public UUID getId() {
    return id;
  }

  public String getCanonicalEmail() {
    return canonicalEmail;
  }

  public Instant getSentAt() {
    return sentAt;
  }

  public boolean isResend() {
    return resend;
  }
}
