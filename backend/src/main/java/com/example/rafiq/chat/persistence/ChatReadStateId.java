package com.example.rafiq.chat.persistence;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/** Composite identity for one user's read state in one chat room */
public class ChatReadStateId implements Serializable {

    private static final long serialVersionUID = 1L;

    private UUID roomId;
    private UUID userId;

    public ChatReadStateId() {}

    public ChatReadStateId(UUID roomId, UUID userId) {
        this.roomId = roomId;
        this.userId = userId;
    }

    public UUID getRoomId() {
        return roomId;
    }

    public UUID getUserId() {
        return userId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ChatReadStateId that)) {
            return false;
        }
        return Objects.equals(roomId, that.roomId) && Objects.equals(userId, that.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(roomId, userId);
    }
}
