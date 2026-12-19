package com.example.rafiq.project.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class ProjectServiceException extends ResponseStatusException {

  private ProjectServiceException(HttpStatus status, String message) {
    super(status, message);
  }

  public static ProjectServiceException projectNotFound() {
    return new ProjectServiceException(HttpStatus.NOT_FOUND, "Project not found");
  }

  public static ProjectServiceException courseNotFound() {
    return new ProjectServiceException(HttpStatus.NOT_FOUND, "Course not found");
  }
}
