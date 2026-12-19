package com.example.rafiq.auth.service.session;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.google.GoogleSignupClaim;
import com.example.rafiq.auth.service.mfa.challenge.MfaChallengeRequiredException;
import com.example.rafiq.auth.service.mfa.challenge.MfaEnrollmentRequiredException;
import com.example.rafiq.auth.service.mfa.challenge.PendingMfaChallenge;
import com.example.rafiq.auth.service.mfa.challenge.PendingMfaEnrollmentChallenge;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

@Service
public class BrowserLoginSession {

  private static final Duration MFA_LIFETIME = Duration.ofMinutes(5);
  private static final Duration ENROLLMENT_LIFETIME = Duration.ofMinutes(15);

  private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
  private final SecurityContextRepository securityContextRepository;

  public BrowserLoginSession(
      SessionAuthenticationStrategy sessionAuthenticationStrategy,
      SecurityContextRepository securityContextRepository) {
    this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
    this.securityContextRepository = securityContextRepository;
  }

  // run the sign-in operation
  public Outcome begin(
      Supplier<AuthenticatedAccount> authenticate,
      PrimaryProof proof,
      HttpServletRequest request,
      HttpServletResponse response) {

    AuthenticatedAccount account;
    try {
      account = authenticate.get();
    }
    // A temporary challenge tied to the user ID, valid for 5 minutes.
    // create the session, rotate its ID, and store a five-minute challenge
    catch (MfaChallengeRequiredException exception) {
      var session = startRestrictedChallengeSession(request);
      session.setAttribute(
          PendingMfaChallenge.SESSION_ATTRIBUTE,
          new PendingMfaChallenge(exception.getUserId(), Instant.now().plus(MFA_LIFETIME)));
      return Outcome.MFA_REQUIRED;
    }
    // A temporary enrollment challenge,valid for 15 minutes.It records whether Google proved the
    // first sign-in step,
    // so the enrollment endpoint knows whether to ask for a password.
    catch (MfaEnrollmentRequiredException exception) {
      /*
      Create a temporary challenge session.rotate the session ID,clears any existing signed-in identity,
      and removes old MFA challenges.This prevents an existing authenticated session from carrying over.
       */
      var session = startRestrictedChallengeSession(request);
      // For the password sign-in path:
      /*
      Store a time-limited enrollment challenge. PendingMfaEnrollmentChallenge record the admin’s user ID
      and an expiry time 15 minutes in the future. It proves that the password step succeeded,
      but it does not authenticate the admin.
       */
      session.setAttribute(
          PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE,
          new PendingMfaEnrollmentChallenge(
              exception.getUserId(),
              Instant.now().plus(ENROLLMENT_LIFETIME),
              proof == PrimaryProof.GOOGLE));
      // This temporary session allows MFA setup only; it is not an authenticated user session.
      return Outcome.MFA_ENROLLMENT_REQUIRED;
    }

    // A full Rafiq session with the local account and its roles.
    establish(account, request, response);
    return Outcome.AUTHENTICATED;
  }

  // called when all required sign-in steps are complete including after MFA verification
  public void establish(
      AuthenticatedAccount account, HttpServletRequest request, HttpServletResponse response) {

    // get the account roles
    // Build Spring authorities from the account’s role codes:ADMIN becomes ROLE_ADMIN
    var authorities =
        account.roleCodes().stream()
            .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
            .toList();

    // build Spring’s authentication object using the local Rafiq account and roles
    // it creates an authenticated token
    // For the password sign-in path:
    // Creates an authenticated token containing the account and its authorities.The credentials are
    // null
    // because the password was already checked; this method doesn’t keep it.
    var authentication =
        UsernamePasswordAuthenticationToken.authenticated(account, null, authorities);

    // rotate the session ID,
    // That rotates the session ID for this custom controller login.
    // Rotate the temporary enrollment session ID before saving full authentication.
    sessionAuthenticationStrategy.onAuthentication(authentication, request, response);

    HttpSession session = request.getSession(false);

    // clear temporary challenges
    if (session != null) clearChallenges(session);

    // saves the security context in the session.
    /*
    SecurityContextHolder makes the identity available to Spring Security during this request.
    The repository call saves that identity in the session for future requests:
     */
    // Creates a SecurityContext,places the authenticated token in it, and sets it as the current
    // request’s security context.
    var context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);
    // Save the context,so Spring can recognize the user on later requests using the session cookie.
    securityContextRepository.saveContext(context, request, response);

    // mark a matching first-time Google link claim as having completed local sign-in
    GoogleSignupClaim.confirmLocalSignIn(request, account.userId(), Instant.now());
  }

  // make sure a pending challenge can’t inherit access from an earlier sign-in in the same browser.
  private HttpSession startRestrictedChallengeSession(HttpServletRequest request) {
    // get the current session
    var session = request.getSession(true);

    // rotate the session ID
    // rotate the session id
    request.changeSessionId();

    // clears any previous signed-in identity
    // A challenge must not inherit a full authentication from an existing browser session.
    // clear any existing signed-in identity
    SecurityContextHolder.clearContext();
    session.removeAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);

    // removes old MFA challenges
    // removes old challenges
    clearChallenges(session);
    return session;
  }

  private void clearChallenges(HttpSession session) {
    session.removeAttribute(PendingMfaChallenge.SESSION_ATTRIBUTE);
    session.removeAttribute(PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE);
  }
}
