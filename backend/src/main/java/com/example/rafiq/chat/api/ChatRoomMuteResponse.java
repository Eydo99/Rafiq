package com.example.rafiq.chat.api;

import java.util.UUID;

public record ChatRoomMuteResponse(UUID roomId, boolean muted) {}
