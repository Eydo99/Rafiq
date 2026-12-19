package com.example.rafiq.auth.api.error;

import com.example.rafiq.auth.service.account.InvalidCredentialException;
import com.example.rafiq.auth.service.account.UsernameAlreadyTakenException;
import com.example.rafiq.auth.service.google.GoogleIdentityAlreadyLinkedException;
import com.example.rafiq.auth.service.mfa.enrollment.TotpAlreadyEnabledException;
import com.example.rafiq.auth.service.mfa.enrollment.TotpEnrollmentAlreadyPendingException;
import com.example.rafiq.auth.service.mfa.enrollment.TotpEnrollmentExpiredException;
import com.example.rafiq.auth.service.mfa.enrollment.TotpEnrollmentNotFoundException;
import com.example.rafiq.auth.service.mfa.enrollment.TotpReplacementNotPendingException;
import com.example.rafiq.auth.service.mfa.totp.InvalidTotpCodeException;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiValidationError> handleValidation(
      MethodArgumentNotValidException exception) {

    Map<String, String> fieldErrors = new TreeMap<>();

    for (FieldError error : exception.getBindingResult().getFieldErrors()) {
      fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
    }

    ApiValidationError response = new ApiValidationError();
    response.setCode("VALIDATION_ERROR");
    response.setMessage("Request validation failed");
    response.setFieldErrors(fieldErrors);

    return ResponseEntity.badRequest().body(response);
  }

  @ExceptionHandler(UsernameAlreadyTakenException.class)
  public ResponseEntity<ApiValidationError> handleUsernameAlreadyTaken(
      UsernameAlreadyTakenException exception) {
    ApiValidationError response = new ApiValidationError();
    response.setCode("USERNAME_UNAVAILABLE");
    response.setMessage("Username is unavailable");
    response.setFieldErrors(Map.of("username", "This username is already in use"));

    return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
  }

  @ExceptionHandler(GoogleIdentityAlreadyLinkedException.class)
  public ResponseEntity<ApiValidationError> handleGoogleIdentityAlreadyLinked(
      GoogleIdentityAlreadyLinkedException exception) {
    return conflict("GOOGLE_IDENTITY_ALREADY_LINKED", "This Google account is already linked");
  }

  @ExceptionHandler(InvalidCredentialException.class)
  public ResponseEntity<ApiValidationError> handleInvalidCredentials(
      InvalidCredentialException exception) {
    ApiValidationError response = new ApiValidationError();
    response.setCode("INVALID_CREDENTIALS");
    response.setMessage("Email or password is incorrect");
    response.setFieldErrors(Map.of());

    return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
  }

  @ExceptionHandler(TotpAlreadyEnabledException.class)
  public ResponseEntity<ApiValidationError> handleTotpAlreadyEnabled(
      TotpAlreadyEnabledException exception) {
    return conflict(
        "TOTP_ALREADY_ENABLED", "Multi-factor authentication is already enabled for this account");
  }

  @ExceptionHandler(TotpEnrollmentAlreadyPendingException.class)
  public ResponseEntity<ApiValidationError> handleTotpEnrollmentAlreadyPending(
      TotpEnrollmentAlreadyPendingException exception) {
    return conflict(
        "TOTP_ENROLLMENT_ALREADY_PENDING",
        "Multi-factor authentication setup is already in progress");
  }

  @ExceptionHandler(TotpEnrollmentNotFoundException.class)
  public ResponseEntity<ApiValidationError> handleTotpEnrollmentNotFound(
      TotpEnrollmentNotFoundException exception) {
    return error(
        HttpStatus.NOT_FOUND,
        "TOTP_ENROLLMENT_NOT_FOUND",
        "No pending multi-factor authentication setup was found",
        Map.of());
  }

  @ExceptionHandler(TotpReplacementNotPendingException.class)
  public ResponseEntity<ApiValidationError> handleTotpReplacementNotPending(
      TotpReplacementNotPendingException exception) {
    return error(
        HttpStatus.NOT_FOUND,
        "TOTP_REPLACEMENT_NOT_PENDING",
        "No pending multi-factor authentication replacement was found",
        Map.of());
  }

  @ExceptionHandler(TotpEnrollmentExpiredException.class)
  public ResponseEntity<ApiValidationError> handleTotpEnrollmentExpired(
      TotpEnrollmentExpiredException exception) {
    return error(
        HttpStatus.GONE,
        "TOTP_ENROLLMENT_EXPIRED",
        "Multi-factor authentication setup has expired; start setup again",
        Map.of());
  }

  @ExceptionHandler(InvalidTotpCodeException.class)
  public ResponseEntity<ApiValidationError> handleInvalidTotpCode(
      InvalidTotpCodeException exception) {
    return error(
        HttpStatus.BAD_REQUEST,
        "INVALID_MFA_CODE",
        "The authenticator or recovery code is invalid",
        Map.of("code", "Enter a current six-digit authenticator code or an unused recovery code"));
  }

  private ResponseEntity<ApiValidationError> conflict(String code, String message) {
    return error(HttpStatus.CONFLICT, code, message, Map.of());
  }

  private ResponseEntity<ApiValidationError> error(
      HttpStatus status, String code, String message, Map<String, String> fieldErrors) {
    ApiValidationError response = new ApiValidationError();
    response.setCode(code);
    response.setMessage(message);
    response.setFieldErrors(fieldErrors);

    return ResponseEntity.status(status).body(response);
  }
}
