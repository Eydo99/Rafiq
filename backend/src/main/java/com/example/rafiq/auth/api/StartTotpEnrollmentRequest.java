package com.example.rafiq.auth.api;

import jakarta.validation.constraints.NotBlank;

public record StartTotpEnrollmentRequest(@NotBlank String currentPassword) {}
