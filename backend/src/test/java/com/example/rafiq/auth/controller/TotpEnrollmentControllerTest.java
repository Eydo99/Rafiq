package com.example.rafiq.auth.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.auth.api.ApiExceptionHandler;
import com.example.rafiq.auth.config.SecurityConfig;
import com.example.rafiq.auth.service.AuthenticatedAccount;
import com.example.rafiq.auth.service.EnrollmentSetup;
import com.example.rafiq.auth.service.TotpEnrollmentService;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TotpEnrollmentController.class)
@Import({
  SecurityConfig.class,
  ApiExceptionHandler.class,
  TotpEnrollmentControllerTest.MockServiceConfiguration.class
})
class TotpEnrollmentControllerTest {

  private static final UUID USER_ID = UUID.fromString("ca8041d3-e7e8-49be-9dd4-12f5b6cc965d");
  private static final AuthenticatedAccount ACCOUNT =
      new AuthenticatedAccount(USER_ID, "student_1", Set.of("STUDENT"));

  @Autowired private MockMvc mockMvc;
  @Autowired private TotpEnrollmentService enrollmentService;

  @BeforeEach
  void resetServiceMock() {
    reset(enrollmentService);
  }

  @Test
  void startsEnrollmentForAuthenticatedAccountAndReturnsSetupUri() throws Exception {
    Instant expiration = Instant.parse("2026-11-20T12:10:00Z");
    String provisioningUri = "otpauth://totp/Rafiq?secret=one-time-test-secret";
    when(enrollmentService.startEnrollment(USER_ID, "current-password"))
        .thenReturn(new EnrollmentSetup(provisioningUri, expiration));

    mockMvc
        .perform(
            post("/api/auth/totp/enrollment/start")
                .with(authenticatedAccount())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"currentPassword":"current-password"}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.provisioningUri").value(provisioningUri))
        .andExpect(jsonPath("$.expirationTime").value(expiration.toString()));

    verify(enrollmentService).startEnrollment(USER_ID, "current-password");
  }

  @Test
  void confirmsEnrollmentAndReturnsNoContent() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/totp/enrollment/confirm")
                .with(authenticatedAccount())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"code":"123456"}
                    """))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(enrollmentService).confirmEnrollment(USER_ID, "123456");
  }

  @Test
  void rejectsMalformedCodeBeforeCallingService() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/totp/enrollment/confirm")
                .with(authenticatedAccount())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"code":"12ab"}
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.fieldErrors.code").exists());

    verifyNoInteractions(enrollmentService);
  }

  @Test
  void rejectsUnauthenticatedEnrollmentRequest() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/totp/enrollment/start")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"currentPassword":"current-password"}
                    """))
        .andExpect(status().isForbidden());

    verifyNoInteractions(enrollmentService);
  }

  @Test
  void rejectsRequestWithoutCsrfToken() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/totp/enrollment/confirm")
                .with(authenticatedAccount())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"code":"123456"}
                    """))
        .andExpect(status().isForbidden());

    verifyNoInteractions(enrollmentService);
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor
      authenticatedAccount() {
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(
            ACCOUNT, null, List.of(new SimpleGrantedAuthority("ROLE_STUDENT")));
    return authentication(authentication);
  }

  @TestConfiguration
  static class MockServiceConfiguration {

    @Bean
    TotpEnrollmentService totpEnrollmentService() {
      return mock(TotpEnrollmentService.class);
    }
  }
}
