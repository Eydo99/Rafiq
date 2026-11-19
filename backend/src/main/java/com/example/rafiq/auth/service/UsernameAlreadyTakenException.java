package com.example.rafiq.auth.service;

public class UsernameAlreadyTakenException extends RuntimeException {
    public UsernameAlreadyTakenException() {
        super("Username is unavailable");
    }
}
