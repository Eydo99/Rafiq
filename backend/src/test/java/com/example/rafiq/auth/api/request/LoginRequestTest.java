package com.example.rafiq.auth.api.request;

import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LoginRequestTest {

  private static ValidatorFactory validatorFactory;
  private static Validator validator;

  @BeforeAll
  static void setUp() {
    validatorFactory = Validation.buildDefaultValidatorFactory();
    validator = validatorFactory.getValidator();
  }

  @AfterAll
  static void tearDown() {
    validatorFactory.close();
  }

  @Test
  void acceptsValidEmailAndPassword() {
    LoginRequest request = validRequest();

    Set<ConstraintViolation<LoginRequest>> violations = validator.validate(request);

    assertTrue(violations.isEmpty());
  }

  @Test
  void acceptsPasswordAtMaximumLength() {
    LoginRequest request = validRequest();
    request.setPassword("p".repeat(128));

    Set<ConstraintViolation<LoginRequest>> violations = validator.validate(request);

    assertTrue(violations.isEmpty());
  }

  @Test
  void rejectsPasswordLongerThanMaximumLength() {
    LoginRequest request = validRequest();
    request.setPassword("p".repeat(129));

    assertHasViolationFor(request, "password");
  }

  @Test
  void rejectsMalformedEmail() {
    LoginRequest request = validRequest();
    request.setEmail("not-an-email");

    assertHasViolationFor(request, "email");
  }

  @Test
  void rejectsBlankEmail() {
    LoginRequest request = validRequest();
    request.setEmail("   ");

    assertHasViolationFor(request, "email");
  }

  @Test
  void rejectsMissingEmail() {
    LoginRequest request = validRequest();
    request.setEmail(null);

    assertHasViolationFor(request, "email");
  }

  @Test
  void rejectsBlankPassword() {
    LoginRequest request = validRequest();
    request.setPassword(" ");

    assertHasViolationFor(request, "password");
  }

  @Test
  void rejectsMissingPassword() {
    LoginRequest request = validRequest();
    request.setPassword(null);

    assertHasViolationFor(request, "password");
  }

  private static LoginRequest validRequest() {
    LoginRequest request = new LoginRequest();
    request.setEmail("student@example.edu");
    request.setPassword("existing-password");
    return request;
  }

  private static void assertHasViolationFor(LoginRequest request, String fieldName) {
    Set<ConstraintViolation<LoginRequest>> violations = validator.validate(request);

    assertTrue(
        violations.stream()
            .anyMatch(violation -> violation.getPropertyPath().toString().equals(fieldName)),
        "Expected a validation error for " + fieldName);
  }
}
