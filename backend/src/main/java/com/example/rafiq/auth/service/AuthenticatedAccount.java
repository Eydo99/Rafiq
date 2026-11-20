package com.example.rafiq.auth.service;

import java.util.Set;
import java.util.UUID;

public class AuthenticatedAccount {

  private final UUID userId;
  private final String username;
  private final Set<String> roleCodes;

  public AuthenticatedAccount(UUID userId, String username, Set<String> roleCodes) {
    this.userId = userId;
    this.username = username;
    this.roleCodes = Set.copyOf(roleCodes);
  }

  public UUID getUserId() {
    return userId;
  }

  public String getUsername() {
    return username;
  }

  public Set<String> getRoleCodes() {
    return roleCodes;
  }
}
