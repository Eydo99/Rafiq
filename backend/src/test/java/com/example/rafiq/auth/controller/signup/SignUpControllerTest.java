package com.example.rafiq.auth.controller.signup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.api.request.SignupRequest;
import com.example.rafiq.auth.api.request.SignupResendRequest;
import com.example.rafiq.auth.api.request.SignupVerifyRequest;
import com.example.rafiq.auth.service.signup.ConfirmSignupService;
import com.example.rafiq.auth.service.signup.Outcome;
import com.example.rafiq.auth.service.signup.SignupOtpDeliveryService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

class SignUpControllerTest {

  private static final String EMAIL = "student@gmail.com";
  private static final String USERNAME = "student_1";
  private static final String PASSWORD = "StrongPass1!";

  private final SignupOtpDeliveryService delivery = mock(SignupOtpDeliveryService.class);
  private final ConfirmSignupService confirmation = mock(ConfirmSignupService.class);
  private final SignUpController controller =
      new SignUpController(Optional.of(delivery), Optional.of(confirmation));

  @Test
  void startAndResendReturnSameAcknowledgementForAllDeliveryOutcomes() {
    var request = signupRequest();
    when(delivery.startAndSend(EMAIL, USERNAME, PASSWORD, Optional.empty()))
        .thenReturn(Outcome.SENT, Outcome.NO_NEW_CODE, Outcome.DELIVERY_FAILED);
    when(delivery.resendAndSend(EMAIL))
        .thenReturn(Outcome.SENT, Outcome.NO_NEW_CODE, Outcome.DELIVERY_FAILED);

    var expected = controller.signup(request, new MockHttpServletRequest());
    assertEquals(HttpStatus.OK, expected.getStatusCode());
    assertEquals(expected, controller.signup(request, new MockHttpServletRequest()));
    assertEquals(expected, controller.signup(request, new MockHttpServletRequest()));
    for (int attempt = 0; attempt < 3; attempt++) {
      assertEquals(expected, controller.resend(new SignupResendRequest(EMAIL)));
    }
  }

  @Test
  void verifiesASixDigitCodeIncludingLeadingZero() {
    var request = new SignupVerifyRequest(EMAIL, "012345");
    when(confirmation.confirm(EMAIL, "012345")).thenReturn(true, false);

    assertEquals(HttpStatus.NO_CONTENT, controller.verify(request).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, controller.verify(request).getStatusCode());
  }

  @Test
  void signupIsUnavailableWithoutEmailDeliveryConfiguration() {
    var unavailable = new SignUpController(Optional.empty(), Optional.of(confirmation));
    var error =
        assertThrows(
            ResponseStatusException.class,
            () -> unavailable.signup(signupRequest(), new MockHttpServletRequest()));
    assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
  }

  private SignupRequest signupRequest() {
    var request = new SignupRequest();
    request.setEmail(EMAIL);
    request.setPassword(PASSWORD);
    request.setUsername(USERNAME);
    return request;
  }
}
