package com.example.rafiq.auth.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class SignupRequest {

    @NotBlank
    @Email
    @Size(max=254)
    private String email;

    @NotBlank
    @Size(min=10,max = 128)
    private String password;

    @NotBlank
    @Size(min=3,max = 30)
    @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]*$")
    private String username;

    public String getUsername() {
        return username;
    }

    public void setUsername(String userName) {
        this.username = userName;
    }

    public SignupRequest(){}

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
