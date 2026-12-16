package com.example.rafiq.auth.service.google;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.entity.AccountProviderIdentityEntity;
import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.AccountProviderIdentityRepository;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.account.LoginService;
import com.example.rafiq.auth.service.mfa.challenge.MfaChallengeRequiredException;
import com.example.rafiq.auth.service.mfa.challenge.MfaEnrollmentRequiredException;
import com.example.rafiq.auth.service.mfa.challenge.PendingMfaChallenge;
import com.example.rafiq.auth.service.mfa.challenge.PendingMfaEnrollmentChallenge;
import com.example.rafiq.auth.service.session.BrowserLoginSession;
import jakarta.validation.Validation;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

class GoogleSignupFlowTest {

  private static final jakarta.validation.ValidatorFactory VALIDATION =
      Validation.buildDefaultValidatorFactory();
  private static final String EMAIL = "Student@gmail.com";
  private static final String SUBJECT = "google-stable-subject";
  private final AccountProviderIdentityRepository identities =
      mock(AccountProviderIdentityRepository.class);
  private final ApplicationUserRepository users = mock(ApplicationUserRepository.class);
  private static final UUID USER_ID = UUID.randomUUID();
  private final LoginService loginService = mock(LoginService.class);
  private final BrowserLoginSession sessions =
      new BrowserLoginSession(
          new ChangeSessionIdAuthenticationStrategy(), new HttpSessionSecurityContextRepository());
  private final MockHttpServletRequest request = new MockHttpServletRequest();
  private final MockHttpServletResponse response = new MockHttpServletResponse();

  @AfterAll
  static void closeValidation() {
    VALIDATION.close();
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void verifiedNewEmailCreatesOnlyATemporarySignupClaim() throws Exception {
    completeCallback(true);

    assertEquals("http://localhost:3000/signup?google=continue", response.getRedirectedUrl());
    var claim = GoogleSignupClaim.read(request, Instant.now()).orElseThrow();
    assertEquals(EMAIL, claim.email());
    assertEquals(SUBJECT, claim.subject());
    assertTrue(GoogleSignupClaim.read(request, claim.expiresAt()).isEmpty());
  }

  @Test
  void linkedSubjectCreatesLocalSessionBeforeLookingUpCurrentEmail() throws Exception {
    givenLinkedUser();
    when(loginService.loginVerifiedGoogleAccount(USER_ID))
        .thenReturn(new AuthenticatedAccount(USER_ID, "student", Set.of("STUDENT")));

    completeCallback(true);

    assertEquals("http://localhost:3000/resources", response.getRedirectedUrl());
    var context =
        (SecurityContext)
            request
                .getSession(false)
                .getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
    assertEquals(
        USER_ID, ((AuthenticatedAccount) context.getAuthentication().getPrincipal()).userId());
    assertTrue(GoogleSignupClaim.read(request, Instant.now()).isEmpty());
    verifyNoInteractions(users);
  }

  @Test
  void linkedAccountWithMfaReceivesOnlyAnMfaChallenge() throws Exception {
    givenLinkedUser();
    when(loginService.loginVerifiedGoogleAccount(USER_ID))
        .thenThrow(new MfaChallengeRequiredException(USER_ID));
    var session = request.getSession();
    session.setAttribute(
        HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
        SecurityContextHolder.createEmptyContext());

    completeCallback(true);

    assertEquals("http://localhost:3000/login/mfa", response.getRedirectedUrl());
    assertNull(
        session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
    assertEquals(
        USER_ID,
        ((PendingMfaChallenge) session.getAttribute(PendingMfaChallenge.SESSION_ATTRIBUTE))
            .getUserId());
  }

  @Test
  void linkedAdminWithoutMfaReceivesOnlyAGoogleBackedEnrollmentChallenge() throws Exception {
    givenLinkedUser();
    when(loginService.loginVerifiedGoogleAccount(USER_ID))
        .thenThrow(new MfaEnrollmentRequiredException(USER_ID));

    completeCallback(true);

    assertEquals(
        "http://localhost:3000/login/mfa/enrollment?google=continue", response.getRedirectedUrl());
    var session = request.getSession(false);
    assertNull(
        session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
    var challenge =
        (PendingMfaEnrollmentChallenge)
            session.getAttribute(PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE);
    assertEquals(USER_ID, challenge.getUserId());
    assertTrue(challenge.isGoogleVerified());
  }

  @Test
  void existingEmailRequiresFreshLocalSignInBeforeExplicitLinking() throws Exception {
    var account = mock(ApplicationUserEntity.class);
    when(account.getId()).thenReturn(USER_ID);
    when(account.getCanonicalEmail()).thenReturn("student@gmail.com");
    when(users.findByCanonicalEmail("student@gmail.com")).thenReturn(Optional.of(account));
    when(users.findById(USER_ID)).thenReturn(Optional.of(account));

    completeCallback(true);

    assertEquals("http://localhost:3000/login?google=existing", response.getRedirectedUrl());
    assertNull(
        request
            .getSession(false)
            .getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
    var claim = GoogleSignupClaim.read(request, Instant.now()).orElseThrow();
    assertFalse(claim.matches("student@gmail.com", Instant.now()));
    assertFalse(flow().linkExistingAccount(USER_ID, claim));
    verify(identities, org.mockito.Mockito.never())
        .saveAndFlush(org.mockito.ArgumentMatchers.any());

    sessions.establish(
        new AuthenticatedAccount(USER_ID, "student", Set.of("STUDENT")), request, response);
    var confirmed = GoogleSignupClaim.read(request, Instant.now()).orElseThrow();
    assertTrue(flow().linkExistingAccount(USER_ID, confirmed));

    var link = org.mockito.ArgumentCaptor.forClass(AccountProviderIdentityEntity.class);
    verify(identities).saveAndFlush(link.capture());
    assertEquals(SUBJECT, link.getValue().getProviderSubject());
    assertEquals(account, link.getValue().getApplicationUser());
  }

  private void givenLinkedUser() {
    var user = mock(ApplicationUserEntity.class);
    when(user.getId()).thenReturn(USER_ID);
    when(identities.findByProviderAndProviderSubject(GoogleSignupFlow.PROVIDER, SUBJECT))
        .thenReturn(
            Optional.of(
                new AccountProviderIdentityEntity(user, GoogleSignupFlow.PROVIDER, SUBJECT)));
  }

  @Test
  void unverifiedGoogleEmailClearsPreviousClaim() throws Exception {
    GoogleSignupClaim.store(
        request, new GoogleSignupClaim(EMAIL, SUBJECT, Instant.now().plusSeconds(60)));

    completeCallback(false);

    assertEquals("http://localhost:3000/login?google=unavailable", response.getRedirectedUrl());
    assertTrue(GoogleSignupClaim.read(request, Instant.now()).isEmpty());
    verifyNoInteractions(identities, users);
  }

  private void completeCallback(boolean verified) throws Exception {
    var principal = mock(OidcUser.class);
    when(principal.getEmail()).thenReturn(EMAIL);
    when(principal.getSubject()).thenReturn(SUBJECT);
    when(principal.getEmailVerified()).thenReturn(verified);
    flow()
        .handleSuccess(
            request, response, new OAuth2AuthenticationToken(principal, List.of(), "google"));
  }

  private GoogleSignupFlow flow() {
    return new GoogleSignupFlow(
        identities,
        users,
        VALIDATION.getValidator(),
        loginService,
        sessions,
        URI.create("http://localhost:3000"),
        URI.create("http://localhost:8080/login/oauth2/code/google"));
  }
}
