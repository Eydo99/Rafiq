package com.example.rafiq.auth.controller.session;

import com.example.rafiq.auth.api.request.LoginRequest;
import com.example.rafiq.auth.api.request.VerifyMfaLoginRequest;
import com.example.rafiq.auth.api.response.LoginChallengeAck;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.account.LoginService;
import com.example.rafiq.auth.service.mfa.challenge.MfaLoginService;
import com.example.rafiq.auth.service.mfa.challenge.PendingMfaChallenge;
import com.example.rafiq.auth.service.session.BrowserLoginSession;
import com.example.rafiq.auth.service.session.Outcome;
import com.example.rafiq.auth.service.session.PrimaryProof;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class LoginController {

  private final LoginService loginService;
  private final MfaLoginService mfaLoginService;
  private final BrowserLoginSession browserLoginSession;

  public LoginController(
      LoginService loginService,
      MfaLoginService mfaLoginService,
      BrowserLoginSession browserLoginSession) {
    this.loginService = loginService;
    this.mfaLoginService = mfaLoginService;
    this.browserLoginSession = browserLoginSession;
  }

  @PostMapping("/login")
  public ResponseEntity<?> login(
      @Valid @RequestBody LoginRequest loginRequest,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {

    var outcome =
        browserLoginSession.begin(
            // pass password verification to LoginService
            () -> loginService.login(loginRequest.getEmail(), loginRequest.getPassword()),
            PrimaryProof.PASSWORD,
            servletRequest,
            servletResponse);

    // If sign-in is complete,it returns 204 No Content
    if (outcome == Outcome.AUTHENTICATED) {
      return ResponseEntity.noContent().build();
    }
    // If another step is required,it returns 202 Accepted with MFA_REQUIRED or
    // MFA_ENROLLMENT_REQUIRED,which tells the frontend which screen to open.
    return ResponseEntity.accepted().body(new LoginChallengeAck(outcome.name()));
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

    // rotate the session ID, clear the challenge, and save the signed-in Rafiq session.
    // remove the challenge from session
    browserLoginSession.establish(account, servletRequest, servletResponse);
    /*
    The browser keeps the session cookie; the server keeps the security context.
    The controller returns 204 No Content, without putting a password, hash, or session ID in the response body.
     */
    return ResponseEntity.noContent().build();
  }
}
