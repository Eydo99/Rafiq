package com.example.rafiq.auth.controller.mfa.enrollment;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.auth.api.error.ApiExceptionHandler;
import com.example.rafiq.auth.api.response.EnrollmentSetup;
import com.example.rafiq.auth.config.SecurityConfig;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.mfa.challenge.PendingMfaEnrollmentChallenge;
import com.example.rafiq.auth.service.mfa.enrollment.MfaEnrollmentConfirmation;
import com.example.rafiq.auth.service.mfa.enrollment.TotpEnrollmentService;
import com.example.rafiq.auth.service.session.BrowserLoginSession;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(AdminMfaEnrollmentController.class)
@Import({
  SecurityConfig.class,
  BrowserLoginSession.class,
  ApiExceptionHandler.class,
  AdminMfaEnrollmentControllerTest.MockServiceConfiguration.class,
  AdminMfaEnrollmentControllerTest.ProtectedAdminRoute.class
})
class AdminMfaEnrollmentControllerTest {

  private static final UUID ADMIN_ID = UUID.fromString("d6632e4b-22b2-4ea4-8bb8-73b8e88046ce");

  @Autowired private MockMvc mockMvc;
  @Autowired private TotpEnrollmentService enrollmentService;

  @BeforeEach
  void resetServiceMock() {
    reset(enrollmentService);
  }

  @Test
  void startsEnrollmentWithoutPasswordOnlyForGoogleBackedChallenge() throws Exception {
    MockHttpSession passwordSession = validChallengeSession();
    mockMvc
        .perform(
            post("/api/auth/login/mfa/enrollment/start/google")
                .session(passwordSession)
                .with(csrf()))
        .andExpect(status().isUnauthorized());
    verifyNoInteractions(enrollmentService);

    MockHttpSession googleSession = new MockHttpSession();
    googleSession.setAttribute(
        PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE,
        new PendingMfaEnrollmentChallenge(ADMIN_ID, Instant.now().plusSeconds(60), true));
    when(enrollmentService.startGoogleAdminEnrollment(ADMIN_ID))
        .thenReturn(
            new EnrollmentSetup(
                "otpauth://totp/Rafiq?secret=test", Instant.now().plusSeconds(600)));
    mockMvc
        .perform(
            post("/api/auth/login/mfa/enrollment/start/google").session(googleSession).with(csrf()))
        .andExpect(status().isOk())
        .andExpect(header().string("Cache-Control", "no-store"));
    verify(enrollmentService).startGoogleAdminEnrollment(ADMIN_ID);
  }

  @Test
  void startsEnrollmentWithAValidAdminChallengeAndDoesNotCacheSetupSecret() throws Exception {
    MockHttpSession session = validChallengeSession();
    Instant expiresAt = Instant.parse("2026-11-27T12:10:00Z");
    String provisioningUri = "otpauth://totp/Rafiq?secret=one-time-test-secret";
    when(enrollmentService.startEnrollment(ADMIN_ID, "current-password"))
        .thenReturn(new EnrollmentSetup(provisioningUri, expiresAt));

    mockMvc
        .perform(
            post("/api/auth/login/mfa/enrollment/start")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"current-password\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.provisioningUri").value(provisioningUri))
        .andExpect(jsonPath("$.expirationTime").value(expiresAt.toString()))
        .andExpect(header().string("Cache-Control", "no-store"));

    verify(enrollmentService).startEnrollment(ADMIN_ID, "current-password");
  }

  @Test
  void confirmsEnrollmentReturnsRecoveryCodesAndConsumesChallenge() throws Exception {
    MockHttpSession session = validChallengeSession();
    List<String> recoveryCodes = List.of("recovery-code-01", "recovery-code-02");
    AuthenticatedAccount account =
        new AuthenticatedAccount(ADMIN_ID, "admin_1", java.util.Set.of("ADMIN"));
    when(enrollmentService.confirmEnrollmentAndAuthenticate(ADMIN_ID, "123456"))
        .thenReturn(new MfaEnrollmentConfirmation(account, recoveryCodes));

    mockMvc
        .perform(
            post("/api/auth/login/mfa/enrollment/confirm")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"123456\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.recoveryCodes[0]").value("recovery-code-01"))
        .andExpect(jsonPath("$.recoveryCodes[1]").value("recovery-code-02"))
        .andExpect(header().string("Cache-Control", "no-store"));

    verify(enrollmentService).confirmEnrollmentAndAuthenticate(ADMIN_ID, "123456");
    assertNull(session.getAttribute(PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE));
    Object storedContext =
        session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
    assertNotNull(storedContext);
    org.junit.jupiter.api.Assertions.assertTrue(storedContext instanceof SecurityContext);

    mockMvc
        .perform(get("/api/test/admin").session(session))
        .andExpect(status().isOk())
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                .string("admin_1"));
  }

  @Test
  void rejectsEnrollmentWithoutAChallenge() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/login/mfa/enrollment/start")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"current-password\"}"))
        .andExpect(status().isUnauthorized());

    verifyNoInteractions(enrollmentService);
  }

  @Test
  void rejectsExpiredChallengeAndRemovesItFromSession() throws Exception {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(
        PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE,
        new PendingMfaEnrollmentChallenge(ADMIN_ID, Instant.now().minusSeconds(1)));

    mockMvc
        .perform(
            post("/api/auth/login/mfa/enrollment/start")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"current-password\"}"))
        .andExpect(status().isUnauthorized());

    assertNull(session.getAttribute(PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE));
    verifyNoInteractions(enrollmentService);
  }

  @Test
  void rejectsChallengeWhenSessionAlreadyHasAuthenticatedContext() throws Exception {
    MockHttpSession session = validChallengeSession();
    session.setAttribute(
        HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
        org.springframework.security.core.context.SecurityContextHolder.createEmptyContext());

    mockMvc
        .perform(
            post("/api/auth/login/mfa/enrollment/start")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"current-password\"}"))
        .andExpect(status().isUnauthorized());

    verifyNoInteractions(enrollmentService);
  }

  @Test
  void rejectsMalformedConfirmationCodeBeforeCallingService() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/login/mfa/enrollment/confirm")
                .session(validChallengeSession())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"bad\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.fieldErrors.code").exists());

    verifyNoInteractions(enrollmentService);
  }

  @Test
  void requiresCsrfForEnrollmentMutation() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/login/mfa/enrollment/start")
                .session(validChallengeSession())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"current-password\"}"))
        .andExpect(status().isForbidden());

    verifyNoInteractions(enrollmentService);
  }

  private MockHttpSession validChallengeSession() {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(
        PendingMfaEnrollmentChallenge.SESSION_ATTRIBUTE,
        new PendingMfaEnrollmentChallenge(ADMIN_ID, Instant.now().plusSeconds(300)));
    return session;
  }

  @TestConfiguration
  static class MockServiceConfiguration {

    @Bean
    TotpEnrollmentService totpEnrollmentService() {
      return mock(TotpEnrollmentService.class);
    }
  }

  @RestController
  static class ProtectedAdminRoute {

    @GetMapping("/api/test/admin")
    String adminRoute(org.springframework.security.core.Authentication authentication) {
      AuthenticatedAccount account = (AuthenticatedAccount) authentication.getPrincipal();
      return account.username();
    }
  }
}
