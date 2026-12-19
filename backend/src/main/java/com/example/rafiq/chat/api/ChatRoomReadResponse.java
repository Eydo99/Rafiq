package com.example.rafiq.chat.api;

import java.util.UUID;

/** Read boundaries used by the chat client to clear the badge and place its New marker. */
public record ChatRoomReadResponse(UUID newMarkerAfterMessageId, UUID lastReadMessageId) {}
