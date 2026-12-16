package com.example.rafiq.chat.api;

import java.time.Instant;
import java.util.UUID;

public record ChatMuteResponse(UUID userId, Instant expiresAt, String reason) {}
