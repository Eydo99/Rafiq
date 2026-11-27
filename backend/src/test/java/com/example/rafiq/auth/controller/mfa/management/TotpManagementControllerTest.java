package com.example.rafiq.auth.controller.mfa.management;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.auth.api.error.ApiExceptionHandler;
import com.example.rafiq.auth.config.SecurityConfig;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.mfa.totp.TotpManagementService;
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

@WebMvcTest(TotpManagementController.class)
@Import({
  SecurityConfig.class,
  ApiExceptionHandler.class,
  TotpManagementControllerTest.MockServiceConfiguration.class
})
class TotpManagementControllerTest {

  private static final UUID USER_ID = UUID.fromString("ae8041d3-e7e8-49be-9dd4-12f5b6cc965d");
  private static final AuthenticatedAccount STUDENT =
      new AuthenticatedAccount(USER_ID, "student_1", Set.of("STUDENT"));
  private static final AuthenticatedAccount ADMIN =
      new AuthenticatedAccount(USER_ID, "admin_1", Set.of("ADMIN"));

  @Autowired private MockMvc mockMvc;
  @Autowired private TotpManagementService managementService;

  @BeforeEach
  void resetServiceMock() {
    reset(managementService);
  }

  @Test
  void returnsTotpStatusWithoutCaching() throws Exception {
    when(managementService.isEnabled(USER_ID)).thenReturn(true);

    mockMvc
        .perform(get("/api/auth/totp/status").with(authenticatedStudent()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.enabled").value(true))
        .andExpect(header().string("Cache-Control", "no-store"));

    verify(managementService).isEnabled(USER_ID);
  }

  @Test
  void rejectsUnauthenticatedStatusRequest() throws Exception {
    mockMvc.perform(get("/api/auth/totp/status")).andExpect(status().isForbidden());

    verifyNoInteractions(managementService);
  }

  @Test
  void disablesMfaForStudentAfterPassingProofToService() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/totp/disable")
                .with(authenticatedStudent())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"current-password\",\"code\":\"123456\"}"))
        .andExpect(status().isNoContent());

    verify(managementService).disable(USER_ID, "current-password", "123456");
  }

  @Test
  void rejectsAdminDisableBeforeCallingService() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/totp/disable")
                .with(authenticatedAdmin())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"current-password\",\"code\":\"123456\"}"))
        .andExpect(status().isForbidden());

    verifyNoInteractions(managementService);
  }

  @Test
  void rejectsMalformedDisableProofBeforeCallingService() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/totp/disable")
                .with(authenticatedStudent())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"current-password\",\"code\":\"bad\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.fieldErrors.code").exists());

    verifyNoInteractions(managementService);
  }

  @Test
  void rejectsDisableWithoutCsrfToken() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/totp/disable")
                .with(authenticatedStudent())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"current-password\",\"code\":\"123456\"}"))
        .andExpect(status().isForbidden());

    verifyNoInteractions(managementService);
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor
      authenticatedStudent() {
    return authenticated(STUDENT, "ROLE_STUDENT");
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor
      authenticatedAdmin() {
    return authenticated(ADMIN, "ROLE_ADMIN");
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor authenticated(
      AuthenticatedAccount account, String authority) {
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(
            account, null, List.of(new SimpleGrantedAuthority(authority)));
    return authentication(authentication);
  }

  @TestConfiguration
  static class MockServiceConfiguration {

    @Bean
    TotpManagementService totpManagementService() {
      return mock(TotpManagementService.class);
    }
  }
}
