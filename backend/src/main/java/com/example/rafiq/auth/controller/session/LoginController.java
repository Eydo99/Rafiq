package com.example.rafiq.auth.controller.session;

import com.example.rafiq.auth.api.request.LoginRequest;
import com.example.rafiq.auth.api.request.VerifyMfaLoginRequest;
import com.example.rafiq.auth.api.response.LoginChallengeAck;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.account.LoginService;
import com.example.rafiq.auth.service.mfa.challenge.MfaChallengeRequiredException;
import com.example.rafiq.auth.service.mfa.challenge.MfaEnrollmentRequiredException;
import com.example.rafiq.auth.service.mfa.challenge.MfaLoginService;
import com.example.rafiq.auth.service.mfa.challenge.PendingMfaChallenge;
import com.example.rafiq.auth.service.mfa.challenge.PendingMfaEnrollmentChallenge;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.time.Duration;
import java.time.Instant;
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
@RequestMapping("/api/auth")
public class LoginController {

  private static final int EXPIRATION_DURATION = 5;
  private static final int ENROLLMENT_EXPIRATION_DURATION = 15;

  private final LoginService loginService;
  private final MfaLoginService mfaLoginService;
  private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
  private final SecurityContextRepository securityContextRepository;

  public LoginController(
      LoginService loginService,
      MfaLoginService mfaLoginService,
      SessionAuthenticationStrategy sessionAuthenticationStrategy,
      SecurityContextRepository securityContextRepository) {
    this.loginService = loginService;
    this.mfaLoginService = mfaLoginService;
    this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
    this.securityContextRepository = securityContextRepository;
  }

  @PostMapping("/login")
  public ResponseEntity<?> login(
      @Valid @RequestBody LoginRequest loginRequest,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {

    AuthenticatedAccount account;
    try {
      account = loginService.login(loginRequest.getEmail(), loginRequest.getPassword());

      // create the session, rotate its ID, and store a five-minute challenge
    } catch (MfaChallengeRequiredException e) {

      HttpSession session = startRestrictedChallengeSession(servletRequest);

      session.setAttribute(
          PendingMfaChallenge.SESSION_ATTRIBUTE,
          new PendingMfaChallenge(
              e.getUserId(), Instant.now().plus(Duration.ofMinutes(EXPIRATION_DURATION))));

      return ResponseEntity.accepted().body(new LoginChallengeAck("MFA_REQUIRED"));
    } catch (MfaEnrollmentRequiredException e) {

      /*
      Create a temporary challenge session.rotate the session ID,clears any existing signed-in identity,
      and removes old MFA challenges.This prevents an existing authenticated session from carrying over.
       */
      HttpSession session = startRestrictedChallengeSession(servletRequest);

      /*
      Store a time-limited enrollment challenge. PendingMfaEnrollmentChallenge record the admin’s user ID
      and an expiry time 15 minutes in the future. It proves that the password step succeeded,
      but it does not authenticate the admin.
       */
      session.setAttribute(
          PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE,
          new PendingMfaEnrollmentChallenge(
              e.getUserId(),
              Instant.now().plus(Duration.ofMinutes(ENROLLMENT_EXPIRATION_DURATION))));

      // This temporary session allows MFA setup only; it is not an authenticated user session.
      return ResponseEntity.accepted().body(new LoginChallengeAck("MFA_ENROLLMENT_REQUIRED"));
    }

    return establishAuthenticatedSession(account, servletRequest, servletResponse);
  }

  private HttpSession startRestrictedChallengeSession(HttpServletRequest servletRequest) {

    // get the current session
    HttpSession session = servletRequest.getSession(true);

    // rotate the session id
    servletRequest.changeSessionId();

    // A challenge must not inherit a full authentication from an existing browser session.
    // clear any existing signed-in identity
    SecurityContextHolder.clearContext();
    session.removeAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);

    // removes old MFA challenges
    session.removeAttribute(PendingMfaChallenge.SESSION_ATTRIBUTE);
    session.removeAttribute(PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE);
    return session;
  }

  @PostMapping("/login/mfa/verify")
  public ResponseEntity<Void> verifyMfaLogin(
      @Valid @RequestBody VerifyMfaLoginRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {

    // get the current session
    HttpSession session = servletRequest.getSession(false);

    // if there wasn't a created session then user is unauthorized
    if (session == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    // check if session has a pending mfa challenge
    Object value = session.getAttribute(PendingMfaChallenge.SESSION_ATTRIBUTE);

    // if there isn't a pending challenge n session then user is unauthorized
    if (!(value instanceof PendingMfaChallenge challenge)) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    // If the challenge has expired, remove it from the session and return 401
    if (challenge.isExpired(Instant.now())) {
      session.removeAttribute(PendingMfaChallenge.SESSION_ATTRIBUTE);
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    // verify that code matches current window
    AuthenticatedAccount account = mfaLoginService.verify(challenge.getUserId(), request.code());

    // remove the challenge from session
    session.removeAttribute(PendingMfaChallenge.SESSION_ATTRIBUTE);

    return establishAuthenticatedSession(account, servletRequest, servletResponse);
  }

  private ResponseEntity<Void> establishAuthenticatedSession(
      AuthenticatedAccount account,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {
    var authorities =
        account.roleCodes().stream()
            .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
            .toList();

    // it creates an authenticated token
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(account, null, authorities);

    // That rotates the session ID for this custom controller login.
    sessionAuthenticationStrategy.onAuthentication(authentication, servletRequest, servletResponse);

    /*
    SecurityContextHolder makes the identity available to Spring Security during this request.
    The repository call saves that identity in the session for future requests:
     */
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);
    securityContextRepository.saveContext(context, servletRequest, servletResponse);

    /*
    The browser keeps the session cookie; the server keeps the security context.
    The controller returns 204 No Content, without putting a password, hash, or session ID in the response body.
     */
    return ResponseEntity.noContent().build();
  }
}
