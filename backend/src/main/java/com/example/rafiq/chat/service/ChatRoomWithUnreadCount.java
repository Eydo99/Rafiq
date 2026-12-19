package com.example.rafiq.chat.service;

import com.example.rafiq.chat.api.ChatRoomResponse;
import com.example.rafiq.chat.persistence.ChatRoomEntity;

public record ChatRoomWithUnreadCount(
    ChatRoomEntity room,
    int unreadCount,
    boolean muted,
    boolean canPinAnnouncements,
    boolean canPostAnnouncements,
    Integer announcementMemberCount,
    ChatRoomResponse.LastMessage lastMessage) {

  public ChatRoomWithUnreadCount(
      ChatRoomEntity room,
      int unreadCount,
      boolean muted,
      boolean canPinAnnouncements,
      boolean canPostAnnouncements,
      Integer announcementMemberCount) {
    this(
        room,
        unreadCount,
        muted,
        canPinAnnouncements,
        canPostAnnouncements,
        announcementMemberCount,
        null);
  }
}
