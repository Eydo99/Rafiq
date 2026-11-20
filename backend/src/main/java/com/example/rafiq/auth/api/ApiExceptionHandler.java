package com.example.rafiq.auth.api;

import com.example.rafiq.auth.service.InvalidCredentialException;
import com.example.rafiq.auth.service.UsernameAlreadyTakenException;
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

  @ExceptionHandler(InvalidCredentialException.class)
  public ResponseEntity<ApiValidationError> handleInvalidCredentials(
      InvalidCredentialException exception) {
    ApiValidationError response = new ApiValidationError();
    response.setCode("INVALID_CREDENTIALS");
    response.setMessage("Email or password is incorrect");
    response.setFieldErrors(Map.of());

    return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
  }
}
