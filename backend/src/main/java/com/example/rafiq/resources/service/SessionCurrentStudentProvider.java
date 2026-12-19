package com.example.rafiq.resources.service;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class SessionCurrentStudentProvider implements CurrentStudentProvider {
  @Override
  public UUID currentStudentId() {
    var auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null
        || !auth.isAuthenticated()
        || !(auth.getPrincipal() instanceof AuthenticatedAccount account)) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
    return account.getUserId();
  }
}
