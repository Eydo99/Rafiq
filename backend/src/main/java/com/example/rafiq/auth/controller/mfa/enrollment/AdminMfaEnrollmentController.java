package com.example.rafiq.auth.controller.mfa.enrollment;

import com.example.rafiq.auth.api.request.ConfirmTotpEnrollmentRequest;
import com.example.rafiq.auth.api.request.StartTotpEnrollmentRequest;
import com.example.rafiq.auth.api.response.EnrollmentSetup;
import com.example.rafiq.auth.api.response.RecoveryCodesAck;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.mfa.challenge.PendingMfaEnrollmentChallenge;
import com.example.rafiq.auth.service.mfa.enrollment.MfaEnrollmentConfirmation;
import com.example.rafiq.auth.service.mfa.enrollment.TotpEnrollmentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/login/mfa/enrollment")
public class AdminMfaEnrollmentController {

  private final TotpEnrollmentService enrollmentService;
  private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
  private final SecurityContextRepository securityContextRepository;

  public AdminMfaEnrollmentController(
      TotpEnrollmentService enrollmentService,
      SessionAuthenticationStrategy sessionAuthenticationStrategy,
      SecurityContextRepository securityContextRepository) {
    this.enrollmentService = enrollmentService;
    this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
    this.securityContextRepository = securityContextRepository;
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

    // remove the enrollment challenge so it can’t be reused.
    request.getSession(false).removeAttribute(PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE);

    establishAuthenticatedSession(confirmation.account(), request, response);

    // return the recovery codes with Cache-Control: no-store.
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(new RecoveryCodesAck(confirmation.recoveryCodes()));
  }

  private void establishAuthenticatedSession(
      AuthenticatedAccount account, HttpServletRequest request, HttpServletResponse response) {

    // Build Spring authorities from the account’s role codes:ADMIN becomes ROLE_ADMIN
    Set<SimpleGrantedAuthority> authorities =
        account.roleCodes().stream()
            .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
            .collect(Collectors.toUnmodifiableSet());

    // Creates an authenticated token containing the account and its authorities.The credentials are
    // null
    // because the password was already checked; this method doesn’t keep it.
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(account, null, authorities);

    // Rotate the temporary enrollment session ID before saving full authentication.
    sessionAuthenticationStrategy.onAuthentication(authentication, request, response);

    // Creates a SecurityContext,places the authenticated token in it, and sets it as the current
    // request’s security context.
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);

    // Save the context,so Spring can recognize the user on later requests using the session cookie.
    securityContextRepository.saveContext(context, request, response);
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
