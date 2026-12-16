package com.example.rafiq.chat.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "chat_read_state")
@IdClass(ChatReadStateId.class)
public class ChatReadStateEntity {

    @Id
    @Column(name = "room_id", nullable = false)
    private UUID roomId;

    @Id
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "last_read_message_id")
    private UUID lastReadMessageId;

    @Column(name = "last_read_at", nullable = false)
    private Instant lastReadAt;

    @Column(name = "is_muted", nullable = false)
    private boolean muted;

    protected ChatReadStateEntity() {}

    public ChatReadStateEntity(UUID roomId, UUID userId, UUID lastReadMessageId) {
        this.roomId = roomId;
        this.userId = userId;
        this.lastReadMessageId = lastReadMessageId;
    }

    @PrePersist
    void initializeLastReadAt() {
        if (lastReadAt == null) {
            lastReadAt = Instant.now();
        }
    }

    public UUID getRoomId() {
        return roomId;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getLastReadMessageId() {
        return lastReadMessageId;
    }

    public Instant getLastReadAt() {
        return lastReadAt;
    }

    public boolean isMuted() {
        return muted;
    }

    public void markReadThrough(UUID messageId) {
        this.lastReadMessageId = messageId;
        this.lastReadAt = Instant.now();
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }
}
