package com.example.rafiq.chat.api;

import com.example.rafiq.chat.enums.MuteDuration;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ChatMuteRequest(
        @NotNull UUID userId, @NotNull MuteDuration duration, String reason) {}
