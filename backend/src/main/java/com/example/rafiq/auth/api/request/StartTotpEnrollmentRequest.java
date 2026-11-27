package com.example.rafiq.auth.api.request;

import jakarta.validation.constraints.NotBlank;

public record StartTotpEnrollmentRequest(@NotBlank String currentPassword) {}
