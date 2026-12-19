package com.example.rafiq.chat.api;

import jakarta.validation.constraints.NotNull;

public record ChatRoomMuteRequest(@NotNull Boolean muted) {}
