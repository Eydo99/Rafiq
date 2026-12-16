package com.example.rafiq.auth.service.signup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;

class SignupOtpDeliveryServiceTest {

  private static final String EMAIL = "student@gmail.com";
  private static final String USERNAME = "student_1";
  private static final String PASSWORD = "ExamplePassword1!";

  private final StartSignupService startSignup = mock(StartSignupService.class);
  private final ResendSignupService resendSignup = mock(ResendSignupService.class);
  private final SignupOtpEmailSender emailSender = mock(SignupOtpEmailSender.class);
  private final SignupOtpDeliveryService delivery =
      new SignupOtpDeliveryService(startSignup, resendSignup, emailSender);
  private final IssuedCode issued = new SignupOtpCodeService(new byte[32]).issue(UUID.randomUUID());

  @Test
  void sendsOnlyAfterPendingSignupCreationReturns() {
    String submittedEmail = " " + EMAIL + " ";
    when(startSignup.startNewSignup(submittedEmail, USERNAME, PASSWORD, Optional.empty()))
        .thenReturn(Optional.of(issued));

    assertEquals(Outcome.SENT, delivery.startAndSend(submittedEmail, USERNAME, PASSWORD));

    var order = inOrder(startSignup, emailSender);
    order.verify(startSignup).startNewSignup(submittedEmail, USERNAME, PASSWORD, Optional.empty());
    order.verify(emailSender).send(EMAIL, issued.code());
  }

  @Test
  void doesNotSendWhenNoNewCodeWasIssued() {
    when(startSignup.startNewSignup(EMAIL, USERNAME, PASSWORD, Optional.empty()))
        .thenReturn(Optional.empty());

    assertEquals(Outcome.NO_NEW_CODE, delivery.startAndSend(EMAIL, USERNAME, PASSWORD));
    verifyNoInteractions(emailSender);
  }

  @Test
  void doesNotSendIfPendingSignupCreationFails() {
    when(startSignup.startNewSignup(EMAIL, USERNAME, PASSWORD, Optional.empty()))
        .thenThrow(new IllegalStateException("Test persistence failure"));

    assertThrows(
        IllegalStateException.class, () -> delivery.startAndSend(EMAIL, USERNAME, PASSWORD));
    verifyNoInteractions(emailSender);
  }

  @Test
  void reportsDeliveryFailureWithoutUndoingPendingSignupCreation() {
    when(startSignup.startNewSignup(EMAIL, USERNAME, PASSWORD, Optional.empty()))
        .thenReturn(Optional.of(issued));
    doThrow(new MailSendException("Test SMTP failure"))
        .when(emailSender)
        .send(EMAIL, issued.code());

    assertEquals(Outcome.DELIVERY_FAILED, delivery.startAndSend(EMAIL, USERNAME, PASSWORD));

    var order = inOrder(startSignup, emailSender);
    order.verify(startSignup).startNewSignup(EMAIL, USERNAME, PASSWORD, Optional.empty());
    order.verify(emailSender).send(EMAIL, issued.code());
    order.verifyNoMoreInteractions();
  }

  @Test
  void sendsReplacementToStoredRecipientAndReportsSmtpFailure() {
    String storedEmail = "Student@gmail.com";
    when(resendSignup.issueReplacement(EMAIL))
        .thenReturn(Optional.of(new Replacement(storedEmail, issued.code())));
    doThrow(new MailSendException("Test SMTP failure"))
        .when(emailSender)
        .send(storedEmail, issued.code());

    assertEquals(Outcome.DELIVERY_FAILED, delivery.resendAndSend(EMAIL));

    var order = inOrder(resendSignup, emailSender);
    order.verify(resendSignup).issueReplacement(EMAIL);
    order.verify(emailSender).send(storedEmail, issued.code());
  }
}
