package com.example.rafiq.chat.repository;

import java.time.Instant;
import java.util.UUID;

public interface ChatRoomLastMessageProjection {

  UUID getRoomId();

  UUID getMessageId();

  String getContent();

  UUID getSenderId();

  String getSenderUsername();

  Instant getCreatedAt();

  boolean isDeleted();

  boolean isHasAttachment();
}
