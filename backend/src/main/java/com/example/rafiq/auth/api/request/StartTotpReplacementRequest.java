package com.example.rafiq.auth.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record StartTotpReplacementRequest(
    @NotBlank String currentPassword,
    @NotBlank @Pattern(regexp = "(?:[0-9]{6}|[A-Za-z0-9_-]{22})") String code) {}
