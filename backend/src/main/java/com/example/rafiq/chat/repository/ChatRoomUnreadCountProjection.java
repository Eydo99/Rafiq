package com.example.rafiq.chat.repository;

import java.util.UUID;

/** Query projection used to return one unread count per room. */
public interface ChatRoomUnreadCountProjection {

    UUID getRoomId();

    Integer getUnreadCount();

    boolean getMuted();
}
