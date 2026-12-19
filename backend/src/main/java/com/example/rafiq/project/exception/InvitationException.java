package com.example.rafiq.project.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class InvitationException extends ResponseStatusException {

  private final String code;

  public InvitationException(HttpStatus status, String code, String message) {
    super(status, message);
    this.code = code;
  }

  public String getCode() {
    return code;
  }
}
