package com.example.rafiq.chat.config;

import java.time.Instant;

public record CachedMuteStatus(boolean muted, Instant expiresAt) {}
