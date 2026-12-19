package com.example.rafiq.auth.controller.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.auth.api.error.ApiExceptionHandler;
import com.example.rafiq.auth.config.SecurityConfig;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.account.LoginService;
import com.example.rafiq.auth.service.mfa.challenge.MfaChallengeRequiredException;
import com.example.rafiq.auth.service.mfa.challenge.MfaEnrollmentRequiredException;
import com.example.rafiq.auth.service.mfa.challenge.MfaLoginService;
import com.example.rafiq.auth.service.mfa.challenge.PendingMfaChallenge;
import com.example.rafiq.auth.service.mfa.challenge.PendingMfaEnrollmentChallenge;
import com.example.rafiq.auth.service.mfa.totp.InvalidTotpCodeException;
import com.example.rafiq.auth.service.session.BrowserLoginSession;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(LoginController.class)
@Import({
  SecurityConfig.class,
  BrowserLoginSession.class,
  ApiExceptionHandler.class,
  LoginSessionIntegrationTest.TestLoginConfiguration.class,
  LoginSessionIntegrationTest.ProtectedRouteProbe.class
})
class LoginSessionIntegrationTest {

  private static final AuthenticatedAccount TEST_ACCOUNT =
      new AuthenticatedAccount(
          UUID.fromString("9b68a55a-b1ac-44a6-8929-22444591e34c"), "student_1", Set.of("STUDENT"));
  private static final AuthenticatedAccount TEST_ADMIN_ACCOUNT =
      new AuthenticatedAccount(
          UUID.fromString("d6632e4b-22b2-4ea4-8bb8-73b8e88046ce"), "admin_1", Set.of("ADMIN"));
  private static final String VALID_RECOVERY_CODE = "AQIDBAUGBwgJCgsMDQ4PEA";

  @Test
  void passwordLoginForMfaAccountReturnsChallengeWithoutCreatingAuthenticatedSession()
      throws Exception {
    MockHttpSession preLoginSession = new MockHttpSession();
    String oldSessionId = preLoginSession.getId();

    MvcResult loginResult =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .with(csrf())
                    .session(preLoginSession)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "email": "mfa@example.edu",
                          "password": "correct-password"
                        }
                        """))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.status").value("MFA_REQUIRED"))
            .andReturn();

    MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
    assertNotNull(session);
    assertNotEquals(oldSessionId, session.getId());

    PendingMfaChallenge pendingChallenge =
        (PendingMfaChallenge) session.getAttribute(PendingMfaChallenge.SESSION_ATTRIBUTE);
    assertNotNull(pendingChallenge);
    assertEquals(TEST_ACCOUNT.userId(), pendingChallenge.getUserId());
    assertFalse(pendingChallenge.isExpired(Instant.now()));

    assertNull(
        session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));

    mockMvc.perform(get("/api/test/protected").session(session)).andExpect(status().isForbidden());
  }

  @Test
  void passwordLoginForAdminWithoutMfaRequiresEnrollmentWithoutCreatingAuthenticatedSession()
      throws Exception {
    MockHttpSession preLoginSession = new MockHttpSession();
    String oldSessionId = preLoginSession.getId();
    SecurityContext previousContext = SecurityContextHolder.createEmptyContext();
    previousContext.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(TEST_ACCOUNT, null, Set.of()));
    preLoginSession.setAttribute(
        HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, previousContext);

    MvcResult loginResult =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .with(csrf())
                    .session(preLoginSession)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "email": "admin-enrollment@example.edu",
                          "password": "correct-password"
                        }
                        """))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.status").value("MFA_ENROLLMENT_REQUIRED"))
            .andReturn();

    MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
    assertNotNull(session);
    assertNotEquals(oldSessionId, session.getId());
    PendingMfaEnrollmentChallenge challenge =
        (PendingMfaEnrollmentChallenge)
            session.getAttribute(PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE);
    assertNotNull(challenge);
    assertEquals(TEST_ADMIN_ACCOUNT.userId(), challenge.getUserId());
    assertFalse(challenge.isExpired(Instant.now()));
    assertNull(
        session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));

    mockMvc.perform(get("/api/test/protected").session(session)).andExpect(status().isForbidden());
  }

  @Test
  void rejectsTotpVerificationWhenSessionHasNoPendingChallenge() throws Exception {
    MockHttpSession sessionWithoutChallenge = new MockHttpSession();

    mockMvc
        .perform(
            post("/api/auth/login/mfa/verify")
                .with(csrf())
                .session(sessionWithoutChallenge)
                .contentType("application/json")
                .content("{\"code\":\"123456\"}"))
        .andExpect(status().isUnauthorized());

    assertNull(
        sessionWithoutChallenge.getAttribute(
            HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
    mockMvc
        .perform(get("/api/test/protected").session(sessionWithoutChallenge))
        .andExpect(status().isForbidden());
  }

  @Test
  void rejectsExpiredTotpChallengeAndRemovesItFromSession() throws Exception {
    MockHttpSession expiredChallengeSession = new MockHttpSession();
    expiredChallengeSession.setAttribute(
        PendingMfaChallenge.SESSION_ATTRIBUTE,
        new PendingMfaChallenge(TEST_ACCOUNT.userId(), Instant.now().minusSeconds(1)));

    mockMvc
        .perform(
            post("/api/auth/login/mfa/verify")
                .with(csrf())
                .session(expiredChallengeSession)
                .contentType("application/json")
                .content("{\"code\":\"123456\"}"))
        .andExpect(status().isUnauthorized());

    assertNull(expiredChallengeSession.getAttribute(PendingMfaChallenge.SESSION_ATTRIBUTE));
    assertNull(
        expiredChallengeSession.getAttribute(
            HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
  }

  @Test
  void validTotpConsumesPendingChallengeAndCreatesAuthenticatedSession() throws Exception {
    MockHttpSession pendingSession = new MockHttpSession();
    String pendingSessionId = pendingSession.getId();
    pendingSession.setAttribute(
        PendingMfaChallenge.SESSION_ATTRIBUTE,
        new PendingMfaChallenge(TEST_ACCOUNT.userId(), Instant.now().plusSeconds(300)));

    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login/mfa/verify")
                    .with(csrf())
                    .session(pendingSession)
                    .contentType("application/json")
                    .content("{\"code\":\"123456\"}"))
            .andExpect(status().isNoContent())
            .andReturn();

    MockHttpSession authenticatedSession = (MockHttpSession) result.getRequest().getSession(false);
    assertNotNull(authenticatedSession);
    assertNotEquals(pendingSessionId, authenticatedSession.getId());
    assertNull(authenticatedSession.getAttribute(PendingMfaChallenge.SESSION_ATTRIBUTE));

    Object contextValue =
        authenticatedSession.getAttribute(
            HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
    assertTrue(contextValue instanceof SecurityContext);
    SecurityContext securityContext = (SecurityContext) contextValue;
    assertTrue(securityContext.getAuthentication().isAuthenticated());

    mockMvc
        .perform(get("/api/test/protected").session(authenticatedSession))
        .andExpect(status().isOk())
        .andExpect(content().string("student_1"));
  }

  @Test
  void validRecoveryCodeConsumesPendingChallengeAndCreatesAuthenticatedSession() throws Exception {
    MockHttpSession pendingSession = new MockHttpSession();
    pendingSession.setAttribute(
        PendingMfaChallenge.SESSION_ATTRIBUTE,
        new PendingMfaChallenge(TEST_ACCOUNT.userId(), Instant.now().plusSeconds(300)));

    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login/mfa/verify")
                    .with(csrf())
                    .session(pendingSession)
                    .contentType("application/json")
                    .content("{\"code\":\"" + VALID_RECOVERY_CODE + "\"}"))
            .andExpect(status().isNoContent())
            .andReturn();

    MockHttpSession authenticatedSession = (MockHttpSession) result.getRequest().getSession(false);
    assertNotNull(authenticatedSession);
    assertNull(authenticatedSession.getAttribute(PendingMfaChallenge.SESSION_ATTRIBUTE));
    assertTrue(
        authenticatedSession.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)
            instanceof SecurityContext);

    mockMvc
        .perform(get("/api/test/protected").session(authenticatedSession))
        .andExpect(status().isOk())
        .andExpect(content().string("student_1"));
  }

  @Test
  void invalidTotpDoesNotAuthenticateOrRemovePendingChallenge() throws Exception {
    MockHttpSession pendingSession = new MockHttpSession();
    pendingSession.setAttribute(
        PendingMfaChallenge.SESSION_ATTRIBUTE,
        new PendingMfaChallenge(TEST_ACCOUNT.userId(), Instant.now().plusSeconds(300)));

    mockMvc
        .perform(
            post("/api/auth/login/mfa/verify")
                .with(csrf())
                .session(pendingSession)
                .contentType("application/json")
                .content("{\"code\":\"000000\"}"))
        .andExpect(status().isBadRequest());

    assertNotNull(pendingSession.getAttribute(PendingMfaChallenge.SESSION_ATTRIBUTE));
    assertNull(
        pendingSession.getAttribute(
            HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
    mockMvc
        .perform(get("/api/test/protected").session(pendingSession))
        .andExpect(status().isForbidden());
  }

  @Autowired private MockMvc mockMvc;

  @Test
  void loginRotatesSessionPersistsAuthenticationAndLogoutInvalidatesIt() throws Exception {
    MockHttpSession preLoginSession = new MockHttpSession();
    String oldSessionId = preLoginSession.getId();

    MvcResult loginResult =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .with(csrf())
                    .session(preLoginSession)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "email": "student@example.edu",
                          "password": "correct-password"
                        }
                        """))
            .andExpect(status().isNoContent())
            .andExpect(content().string(""))
            .andReturn();

    MockHttpSession authenticatedSession =
        (MockHttpSession) loginResult.getRequest().getSession(false);
    assertNotNull(authenticatedSession);
    assertNotEquals(oldSessionId, authenticatedSession.getId());

    Object storedContext =
        authenticatedSession.getAttribute(
            HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
    assertTrue(storedContext instanceof SecurityContext);
    SecurityContext securityContext = (SecurityContext) storedContext;
    assertTrue(securityContext.getAuthentication().isAuthenticated());
    assertTrue(
        securityContext.getAuthentication().getAuthorities().stream()
            .anyMatch(authority -> authority.getAuthority().equals("ROLE_STUDENT")));

    mockMvc
        .perform(get("/api/test/protected").session(authenticatedSession))
        .andExpect(status().isOk())
        .andExpect(content().string("student_1"));

    mockMvc
        .perform(post("/api/auth/logout").session(authenticatedSession).with(csrf()))
        .andExpect(status().isNoContent());
    assertTrue(authenticatedSession.isInvalid());

    mockMvc.perform(get("/api/test/protected")).andExpect(status().isForbidden());
  }

  @TestConfiguration
  static class TestLoginConfiguration {

    @Bean
    LoginService loginService() {
      PasswordEncoder harmlessTestEncoder =
          new PasswordEncoder() {
            @Override
            public String encode(CharSequence rawPassword) {
              return "test-only-dummy-hash";
            }

            @Override
            public boolean matches(CharSequence rawPassword, String encodedPassword) {
              return false;
            }
          };

      return new LoginService(null, null, null, harmlessTestEncoder) {
        @Override
        public AuthenticatedAccount login(String email, String password) {
          if (email.equals("mfa@example.edu")) {
            throw new MfaChallengeRequiredException(TEST_ACCOUNT.userId());
          }
          if (email.equals("admin-enrollment@example.edu")) {
            throw new MfaEnrollmentRequiredException(TEST_ADMIN_ACCOUNT.userId());
          }
          return TEST_ACCOUNT;
        }
      };
    }

    @Bean
    MfaLoginService mfaLoginService() {
      return new MfaLoginService(null, null, null, null, null) {
        @Override
        public AuthenticatedAccount verify(UUID userId, String code) {
          if (TEST_ACCOUNT.userId().equals(userId)
              && (code.equals("123456") || code.equals(VALID_RECOVERY_CODE))) {
            return TEST_ACCOUNT;
          }
          throw new InvalidTotpCodeException("The authenticator code is invalid");
        }
      };
    }
  }

  @RestController
  static class ProtectedRouteProbe {

    @GetMapping("/api/test/protected")
    ResponseEntity<String> protectedRoute(Authentication authentication) {
      AuthenticatedAccount account = (AuthenticatedAccount) authentication.getPrincipal();
      return ResponseEntity.ok(account.username());
    }
  }
}
