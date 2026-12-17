package com.example.rafiq.chat.persistence;

import com.example.rafiq.chat.enums.ChatMessageKind;
import com.example.rafiq.chat.enums.ChatMessageStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@DynamicUpdate
@Table(name = "chat_messages")
public class ChatMessageEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "room_id", nullable = false)
  private UUID roomId;

  @Column(name = "user_id", nullable = false)
  private UUID userId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private ChatMessageKind kind = ChatMessageKind.TEXT;

  @Column(nullable = false, columnDefinition = "text")
  private String body;

  @Column(name = "reply_to_id")
  private UUID replyToId;

  @Column(name = "attached_item_id")
  private UUID attachedItemId;

  @Column(name = "class_item_id")
  private UUID classItemId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private ChatMessageStatus status = ChatMessageStatus.VISIBLE;

  @Column(name = "pinned_at")
  private Instant pinnedAt;

  @Column(name = "pinned_by")
  private UUID pinnedBy;

  @Column(name = "deleted_at")
  private Instant deletedAt;

  @Column(name = "deleted_by")
  private UUID deletedBy;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected ChatMessageEntity() {}

  public ChatMessageEntity(
      UUID roomId,
      UUID userId,
      ChatMessageKind kind,
      String body,
      UUID replyToId,
      UUID attachedItemId) {
    this.roomId = roomId;
    this.userId = userId;
    this.kind = kind;
    this.body = body;
    this.replyToId = replyToId;
    this.attachedItemId = attachedItemId;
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

  public UUID getRoomId() {
    return roomId;
  }

  public UUID getUserId() {
    return userId;
  }

  public ChatMessageKind getKind() {
    return kind;
  }

  public String getBody() {
    return body;
  }

  public UUID getReplyToId() {
    return replyToId;
  }

  public UUID getAttachedItemId() {
    return attachedItemId;
  }

  public UUID getClassItemId() {
    return classItemId;
  }

  public void linkClassItem(UUID classItemId) {
    this.classItemId = classItemId;
  }

  public ChatMessageStatus getStatus() {
    return status;
  }

  public void setStatus(ChatMessageStatus status) {
    this.status = status;
  }

  public Instant getPinnedAt() {
    return pinnedAt;
  }

  public UUID getPinnedBy() {
    return pinnedBy;
  }

  public void pin(Instant pinnedAt, UUID pinnedBy) {
    this.pinnedAt = pinnedAt;
    this.pinnedBy = pinnedBy;
  }

  public void unpin() {
    this.pinnedAt = null;
    this.pinnedBy = null;
  }

  public Instant getDeletedAt() {
    return deletedAt;
  }

  public void setDeletedAt(Instant deletedAt) {
    this.deletedAt = deletedAt;
  }

  public UUID getDeletedBy() {
    return deletedBy;
  }

  public void setDeletedBy(UUID deletedBy) {
    this.deletedBy = deletedBy;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
