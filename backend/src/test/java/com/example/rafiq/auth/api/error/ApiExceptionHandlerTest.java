package com.example.rafiq.auth.api.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.example.rafiq.auth.service.account.InvalidCredentialException;
import com.example.rafiq.auth.service.account.UsernameAlreadyTakenException;
import com.example.rafiq.auth.service.mfa.enrollment.TotpAlreadyEnabledException;
import com.example.rafiq.auth.service.mfa.enrollment.TotpEnrollmentAlreadyPendingException;
import com.example.rafiq.auth.service.mfa.enrollment.TotpEnrollmentExpiredException;
import com.example.rafiq.auth.service.mfa.enrollment.TotpEnrollmentNotFoundException;
import com.example.rafiq.auth.service.mfa.enrollment.TotpReplacementNotPendingException;
import com.example.rafiq.auth.service.mfa.totp.InvalidTotpCodeException;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

public class ApiExceptionHandlerTest {
  @Test
  void mapsValidationExceptionToBadRequestResponse() throws NoSuchMethodException {
    // Create a BindingResult containing a simulated email validation error.
    BeanPropertyBindingResult bindingResult =
        new BeanPropertyBindingResult(new Object(), "signupRequest");
    bindingResult.addError(
        new FieldError("signupRequest", "email", "must be a well-formed email address"));

    // Spring's exception needs a method parameter. This small method supplies one.
    MethodParameter parameter =
        new MethodParameter(TestEndpoint.class.getDeclaredMethod("signup", Object.class), 0);

    MethodArgumentNotValidException exception =
        new MethodArgumentNotValidException(parameter, bindingResult);

    ApiExceptionHandler handler = new ApiExceptionHandler();
    ResponseEntity<ApiValidationError> response = handler.handleValidation(exception);

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());

    ApiValidationError body = response.getBody();
    assertNotNull(body);
    assertEquals("VALIDATION_ERROR", body.getCode());
    assertEquals("Request validation failed", body.getMessage());
    assertEquals("must be a well-formed email address", body.getFieldErrors().get("email"));
  }

  @Test
  void mapsUsernameConflictToConflictResponse() {
    ApiExceptionHandler handler = new ApiExceptionHandler();

    ResponseEntity<ApiValidationError> response =
        handler.handleUsernameAlreadyTaken(new UsernameAlreadyTakenException());

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("USERNAME_UNAVAILABLE", response.getBody().getCode());
    assertEquals(
        "This username is already in use", response.getBody().getFieldErrors().get("username"));
  }

  @Test
  void mapsInvalidCredentialsToGenericUnauthorizedResponse() {
    ApiExceptionHandler handler = new ApiExceptionHandler();

    ResponseEntity<ApiValidationError> response =
        handler.handleInvalidCredentials(new InvalidCredentialException());

    assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("INVALID_CREDENTIALS", response.getBody().getCode());
    assertEquals("Email or password is incorrect", response.getBody().getMessage());
    assertEquals(java.util.Map.of(), response.getBody().getFieldErrors());
  }

  @Test
  void mapsUnknownEmailAndWrongPasswordToExactlyTheSameResponse() {
    ApiExceptionHandler handler = new ApiExceptionHandler();

    ResponseEntity<ApiValidationError> unknownEmailResponse =
        handler.handleInvalidCredentials(new InvalidCredentialException());
    ResponseEntity<ApiValidationError> wrongPasswordResponse =
        handler.handleInvalidCredentials(new InvalidCredentialException());

    assertEquals(unknownEmailResponse.getStatusCode(), wrongPasswordResponse.getStatusCode());
    assertEquals(
        unknownEmailResponse.getBody().getCode(), wrongPasswordResponse.getBody().getCode());
    assertEquals(
        unknownEmailResponse.getBody().getMessage(), wrongPasswordResponse.getBody().getMessage());
    assertEquals(
        unknownEmailResponse.getBody().getFieldErrors(),
        wrongPasswordResponse.getBody().getFieldErrors());
  }

  @Test
  void mapsAlreadyEnabledTotpToConflict() {
    ResponseEntity<ApiValidationError> response =
        new ApiExceptionHandler()
            .handleTotpAlreadyEnabled(new TotpAlreadyEnabledException("internal detail"));

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("TOTP_ALREADY_ENABLED", response.getBody().getCode());
    assertEquals(
        "Multi-factor authentication is already enabled for this account",
        response.getBody().getMessage());
    assertEquals(java.util.Map.of(), response.getBody().getFieldErrors());
  }

  @Test
  void mapsPendingTotpEnrollmentToConflictWithoutExposingExceptionMessage() {
    ResponseEntity<ApiValidationError> response =
        new ApiExceptionHandler()
            .handleTotpEnrollmentAlreadyPending(
                new TotpEnrollmentAlreadyPendingException("internal detail"));

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("TOTP_ENROLLMENT_ALREADY_PENDING", response.getBody().getCode());
    assertEquals(
        "Multi-factor authentication setup is already in progress",
        response.getBody().getMessage());
  }

  @Test
  void mapsMissingTotpEnrollmentToNotFound() {
    ResponseEntity<ApiValidationError> response =
        new ApiExceptionHandler()
            .handleTotpEnrollmentNotFound(new TotpEnrollmentNotFoundException());

    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("TOTP_ENROLLMENT_NOT_FOUND", response.getBody().getCode());
  }

  @Test
  void mapsMissingTotpReplacementToItsOwnNotFoundResponse() {
    ResponseEntity<ApiValidationError> response =
        new ApiExceptionHandler()
            .handleTotpReplacementNotPending(new TotpReplacementNotPendingException());

    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("TOTP_REPLACEMENT_NOT_PENDING", response.getBody().getCode());
    assertEquals(
        "No pending multi-factor authentication replacement was found",
        response.getBody().getMessage());
  }

  @Test
  void mapsExpiredTotpEnrollmentToGone() {
    ResponseEntity<ApiValidationError> response =
        new ApiExceptionHandler()
            .handleTotpEnrollmentExpired(new TotpEnrollmentExpiredException("internal detail"));

    assertEquals(HttpStatus.GONE, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("TOTP_ENROLLMENT_EXPIRED", response.getBody().getCode());
  }

  @Test
  void mapsInvalidTotpCodeToBadRequest() {
    ResponseEntity<ApiValidationError> response =
        new ApiExceptionHandler()
            .handleInvalidTotpCode(new InvalidTotpCodeException("internal detail"));

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("INVALID_MFA_CODE", response.getBody().getCode());
    assertEquals(
        "Enter a current six-digit authenticator code or an unused recovery code",
        response.getBody().getFieldErrors().get("code"));
    assertFalse(response.getBody().getMessage().contains("internal detail"));
  }

  // Used only to provide a method parameter for the simulated exception.
  private static class TestEndpoint {
    void signup(Object request) {}
  }
}
