package com.example.rafiq.auth.persistence;

import org.hibernate.exception.ConstraintViolationException;

public final class DatabaseConstraints {

  private DatabaseConstraints() {}

  public static String nameOf(Throwable exception) {
    for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation) {
        return violation.getConstraintName();
      }
    }
    return null;
  }
}
