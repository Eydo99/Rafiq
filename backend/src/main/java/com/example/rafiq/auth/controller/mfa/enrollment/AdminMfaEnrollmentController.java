package com.example.rafiq.auth.controller.mfa.enrollment;

import com.example.rafiq.auth.api.request.ConfirmTotpEnrollmentRequest;
import com.example.rafiq.auth.api.request.StartTotpEnrollmentRequest;
import com.example.rafiq.auth.api.response.EnrollmentSetup;
import com.example.rafiq.auth.api.response.RecoveryCodesAck;
import com.example.rafiq.auth.service.mfa.challenge.PendingMfaEnrollmentChallenge;
import com.example.rafiq.auth.service.mfa.enrollment.MfaEnrollmentConfirmation;
import com.example.rafiq.auth.service.mfa.enrollment.TotpEnrollmentService;
import com.example.rafiq.auth.service.session.BrowserLoginSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.time.Instant;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/login/mfa/enrollment")
public class AdminMfaEnrollmentController {

  private final TotpEnrollmentService enrollmentService;
  private final BrowserLoginSession browserLoginSession;

  public AdminMfaEnrollmentController(
      TotpEnrollmentService enrollmentService, BrowserLoginSession browserLoginSession) {
    this.enrollmentService = enrollmentService;
    this.browserLoginSession = browserLoginSession;
  }

  @PostMapping("/start")
  public ResponseEntity<EnrollmentSetup> start(
      HttpServletRequest request,
      @Valid @RequestBody StartTotpEnrollmentRequest enrollmentRequest) {

    // check that the request has a valid enrollment challenge in its server-side session.
    PendingMfaEnrollmentChallenge challenge = getValidChallenge(request);

    // if no valid challenge then this request is unauthorized
    if (challenge == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    // check the password,creates a pending TOTP secret,and returns setup information.
    EnrollmentSetup setup =
        enrollmentService.startEnrollment(
            challenge.getUserId(), enrollmentRequest.currentPassword());

    // the response includes that setup information and Cache-Control: no-store,
    // telling the browser and caches not to store this sensitive response.
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(setup);
  }

  @PostMapping("/start/google")
  public ResponseEntity<EnrollmentSetup> startGoogle(HttpServletRequest request) {
    var challenge = getValidChallenge(request);

    // the server only accepts it if the session’s challenge proves Google completed the first
    // sign-in step
    if (challenge == null || !challenge.isGoogleVerified()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    // The response carries the authenticator setup details and uses no-store because those details
    // contain the setup secret.
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(enrollmentService.startGoogleAdminEnrollment(challenge.getUserId()));
  }

  @PostMapping("/confirm")
  public ResponseEntity<RecoveryCodesAck> confirm(
      HttpServletRequest request,
      HttpServletResponse response,
      @Valid @RequestBody ConfirmTotpEnrollmentRequest enrollmentRequest) {

    // validate the request’s six-digit code and checks the session challenge again.
    PendingMfaEnrollmentChallenge challenge = getValidChallenge(request);
    if (challenge == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    // The service verifies and activates TOTP, generates recovery codes, and returns the account.
    MfaEnrollmentConfirmation confirmation =
        enrollmentService.confirmEnrollmentAndAuthenticate(
            challenge.getUserId(), enrollmentRequest.code());

    // otates the session ID, clears the challenge, and saves the full Rafiq session
    // remove the enrollment challenge so it can’t be reused.
    browserLoginSession.establish(confirmation.account(), request, response);

    // return the recovery codes with Cache-Control: no-store.
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(new RecoveryCodesAck(confirmation.recoveryCodes()));
  }

  private PendingMfaEnrollmentChallenge getValidChallenge(HttpServletRequest request) {

    // looks for an existing session without creating a new one
    HttpSession session = request.getSession(false);

    // reject the request if there’s no session or if the session already contains an authenticated
    // security context
    if (session == null
        || session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)
            != null) return null;

    Object value = session.getAttribute(PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE);

    // check that the session attribute is actually a PendingMfaEnrollmentChallenge
    if (!(value instanceof PendingMfaEnrollmentChallenge challenge)) return null;

    // challenge has expired,it removes it and rejects the request.
    if (challenge.isExpired(Instant.now())) {
      session.removeAttribute(PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE);
      return null;
    }

    // return the challenge so the endpoint can use its user ID.
    return challenge;
  }
}
