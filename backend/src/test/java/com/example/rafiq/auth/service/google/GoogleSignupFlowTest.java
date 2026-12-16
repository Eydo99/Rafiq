package com.example.rafiq.auth.service.google;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.entity.AccountProviderIdentityEntity;
import com.example.rafiq.auth.persistence.repository.AccountProviderIdentityRepository;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import jakarta.validation.Validation;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

class GoogleSignupFlowTest {

  private static final String EMAIL = "Student@gmail.com";
  private static final String SUBJECT = "google-stable-subject";
  private final AccountProviderIdentityRepository identities =
      mock(AccountProviderIdentityRepository.class);
  private final ApplicationUserRepository users = mock(ApplicationUserRepository.class);
  private final MockHttpServletRequest request = new MockHttpServletRequest();
  private final MockHttpServletResponse response = new MockHttpServletResponse();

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
  void linkedSubjectIsResolvedBeforeLookingUpTheCurrentEmail() throws Exception {
    when(identities.findByProviderAndProviderSubject(GoogleSignupFlow.PROVIDER, SUBJECT))
        .thenReturn(Optional.of(mock(AccountProviderIdentityEntity.class)));

    completeCallback(true);

    assertEquals("http://localhost:3000/login?google=existing", response.getRedirectedUrl());
    assertTrue(GoogleSignupClaim.read(request, Instant.now()).isEmpty());
    verifyNoInteractions(users);
  }

  @Test
  void existingEmailDoesNotCreateClaimForAutomaticLinking() throws Exception {
    when(users.existsByCanonicalEmail("student@gmail.com")).thenReturn(true);

    completeCallback(true);

    assertEquals("http://localhost:3000/login?google=existing", response.getRedirectedUrl());
    assertTrue(GoogleSignupClaim.read(request, Instant.now()).isEmpty());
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
    try (var validation = Validation.buildDefaultValidatorFactory()) {
      var flow =
          new GoogleSignupFlow(
              identities,
              users,
              validation.getValidator(),
              URI.create("http://localhost:3000"),
              URI.create("http://localhost:8080/login/oauth2/code/google"));
      flow.handleSuccess(
          request, response, new OAuth2AuthenticationToken(principal, List.of(), "google"));
    }
  }
}
