package com.example.rafiq.auth.service.signup;

import com.example.rafiq.auth.persistence.DatabaseConstraints;
import com.example.rafiq.auth.service.google.GoogleSignupClaim;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mail.MailException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
public class SignupOtpDeliveryService {

  private final StartSignupService startSignup;
  private final ResendSignupService resendSignup;
  private final SignupOtpEmailSender emailSender;

  public SignupOtpDeliveryService(
      StartSignupService startSignup,
      ResendSignupService resendSignup,
      SignupOtpEmailSender emailSender) {
    this.startSignup = startSignup;
    this.resendSignup = resendSignup;
    this.emailSender = emailSender;
  }

  // start a new signup and send the otp via the delivery service
  @Transactional(propagation = Propagation.NEVER)
  public Outcome startAndSend(String email, String username, String password) {
    return startAndSend(email, username, password, Optional.empty());
  }

  @Transactional(propagation = Propagation.NEVER)
  public Outcome startAndSend(
      String email, String username, String password, Optional<GoogleSignupClaim> googleClaim) {
    Optional<IssuedCode> issued;
    try {

      // It calls startNewSignup().If the email already belongs to an account or has a pending
      // signup, that service returns an empty Optional.
      issued = startSignup.startNewSignup(email, username, password, googleClaim);

    } catch (DataIntegrityViolationException exception) {
      if ("unique_pending_signup_email".equals(DatabaseConstraints.nameOf(exception))) {
        return Outcome.NO_NEW_CODE;
      }
      throw exception;
    }

    // The pending signup and initial send history commit before the email is sent.
    return issued.map(code -> send(email.trim(), code.code())).orElse(Outcome.NO_NEW_CODE);
  }

  @Transactional(propagation = Propagation.NEVER)
  public Outcome resendAndSend(String email) {

    // The resend service checks the cooldown and hourly limit,then commits the replacement code’s
    // verifier and the resend-history row.
    return resendSignup
        .issueReplacement(email)

        // The delivery service passes those to the same send() method
        .map(replacement -> send(replacement.recipient(), replacement.code()))

        // If the resend service returns empty, the outcome is NO_NEW_CODE.
        .orElse(Outcome.NO_NEW_CODE);
  }

  // shared method returns SENT if the mail sender returns successfully or DELIVERY_FAILED if it
  // throws a MailException.
  // On SMTP failure,the pending signup and send history are still committed so the user can request
  // another code once the cooldown passes
  private Outcome send(String recipient, String code) {
    try {
      emailSender.send(recipient, code);
      return Outcome.SENT;
    } catch (MailException exception) {
      log.warn("Signup OTP delivery failed ({})", exception.getClass().getSimpleName());
      return Outcome.DELIVERY_FAILED;
    }
  }
}
