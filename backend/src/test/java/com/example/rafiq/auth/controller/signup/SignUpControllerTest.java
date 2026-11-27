package com.example.rafiq.auth.controller.signup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.example.rafiq.auth.api.request.SignupRequest;
import com.example.rafiq.auth.api.response.SignupAck;
import com.example.rafiq.auth.service.account.SignUpService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class SignUpControllerTest {

  private static final String GENERIC_MESSAGE =
      "If an account can be created with this email, we’ll send you instructions.";

  private SignUpService signUpService;
  private SignUpController controller;

  @BeforeEach
  void setUp() {
    signUpService = mock(SignUpService.class);
    controller = new SignUpController(signUpService);
  }

  @Test
  void returnsSameGenericAcknowledgmentForSignupAttempts() {
    SignupRequest request = new SignupRequest();
    request.setEmail("student@example.edu");
    request.setPassword("a-long-passphrase");
    request.setUsername("student_1");

    ResponseEntity<SignupAck> firstResponse = controller.signup(request);
    ResponseEntity<SignupAck> secondResponse = controller.signup(request);

    assertEquals(HttpStatus.OK, firstResponse.getStatusCode());
    assertEquals(firstResponse.getStatusCode(), secondResponse.getStatusCode());
    assertNotNull(firstResponse.getBody());
    assertNotNull(secondResponse.getBody());
    assertEquals(GENERIC_MESSAGE, firstResponse.getBody().message());
    assertEquals(firstResponse.getBody().message(), secondResponse.getBody().message());
    verify(signUpService, org.mockito.Mockito.times(2))
        .register("student@example.edu", "a-long-passphrase", "student_1");
  }
}
