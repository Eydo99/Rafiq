package com.example.rafiq.chat.service;

import java.util.UUID;

/** Previous and new read boundaries returned when a member opens a room. */
public record ChatRoomReadResult(UUID previousReadMessageId, UUID lastReadMessageId) {}
