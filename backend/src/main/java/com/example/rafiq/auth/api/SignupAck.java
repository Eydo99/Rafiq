package com.example.rafiq.auth.api;

public class SignupAck {
    private final String message;

    public SignupAck(String message) {
        this.message = message;
    }

    public String getMessage() {
        return message;
    }

}
