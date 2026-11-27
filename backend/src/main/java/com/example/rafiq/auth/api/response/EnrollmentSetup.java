package com.example.rafiq.auth.api.response;

import java.time.Instant;

public record EnrollmentSetup(String provisioningUri, Instant expirationTime) {}
