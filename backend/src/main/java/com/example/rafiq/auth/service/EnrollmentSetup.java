package com.example.rafiq.auth.service;

import java.time.Instant;

public record EnrollmentSetup(String provisioningUri, Instant expirationTime) {}
