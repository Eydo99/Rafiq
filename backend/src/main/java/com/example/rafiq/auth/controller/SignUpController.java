package com.example.rafiq.auth.controller;

import com.example.rafiq.auth.api.SignupAck;
import com.example.rafiq.auth.api.SignupRequest;
import com.example.rafiq.auth.service.SignUpService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class SignUpController {

    private final SignUpService signUpService;

    public SignUpController(SignUpService signUpService) {
        this.signUpService = signUpService;
    }

    @PostMapping("/signup")
    public ResponseEntity<SignupAck> signup(@Valid @RequestBody SignupRequest request)
    {
        signUpService.register(request.getEmail(), request.getPassword(),request.getUsername());
        return ResponseEntity.ok(
                new SignupAck("If an account can be created with this email, we’ll send you instructions.")
        );
    }
}
