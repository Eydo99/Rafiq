package com.example.rafiq.auth.controller.signup;

import java.net.URI;

public record GoogleSignupDetails(URI authorizationUrl, String email) {}
