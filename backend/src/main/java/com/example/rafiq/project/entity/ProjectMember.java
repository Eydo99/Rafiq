package com.example.rafiq.project.entity;

import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "project_member")
public class ProjectMember {

  @EmbeddedId private ProjectMemberId id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private ProjectMemberRole role;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private ProjectMemberStatus status = ProjectMemberStatus.PENDING;

  @Column(name = "invited_by")
  private UUID invitedBy;

  @Column(name = "invited_at", nullable = false, updatable = false)
  private Instant invitedAt;

  @Column(name = "joined_at")
  private Instant joinedAt;

  public ProjectMember() {}

  public ProjectMember(
      ProjectMemberId id, ProjectMemberRole role, ProjectMemberStatus status, Instant joinedAt) {
    this.id = id;
    this.role = role;
    this.status = status;
    this.joinedAt = joinedAt;
  }

  @PrePersist
  void onCreate() {
    if (invitedAt == null) {
      invitedAt = Instant.now();
    }
  }

  public ProjectMemberId getId() {
    return id;
  }

  public void setId(ProjectMemberId id) {
    this.id = id;
  }

  public ProjectMemberRole getRole() {
    return role;
  }

  public void setRole(ProjectMemberRole role) {
    this.role = role;
  }

  public ProjectMemberStatus getStatus() {
    return status;
  }

  public void setStatus(ProjectMemberStatus status) {
    this.status = status;
  }

  public UUID getInvitedBy() {
    return invitedBy;
  }

  public void setInvitedBy(UUID invitedBy) {
    this.invitedBy = invitedBy;
  }

  public Instant getInvitedAt() {
    return invitedAt;
  }

  public void setInvitedAt(Instant invitedAt) {
    this.invitedAt = invitedAt;
  }

  public Instant getJoinedAt() {
    return joinedAt;
  }

  public void setJoinedAt(Instant joinedAt) {
    this.joinedAt = joinedAt;
  }
}
