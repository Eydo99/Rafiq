package com.example.rafiq.auth.controller.mfa.recovery;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.auth.api.error.ApiExceptionHandler;
import com.example.rafiq.auth.config.SecurityConfig;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.mfa.recovery.RecoveryCodeManagementService;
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

@WebMvcTest(TotpRecoveryCodeController.class)
@Import({
  SecurityConfig.class,
  ApiExceptionHandler.class,
  TotpRecoveryCodeControllerTest.MockServiceConfiguration.class
})
class TotpRecoveryCodeControllerTest {

  private static final UUID USER_ID = UUID.fromString("ae8041d3-e7e8-49be-9dd4-12f5b6cc965d");
  private static final AuthenticatedAccount ACCOUNT =
      new AuthenticatedAccount(USER_ID, "student_1", Set.of("STUDENT"));

  @Autowired private MockMvc mockMvc;
  @Autowired private RecoveryCodeManagementService managementService;

  @BeforeEach
  void resetServiceMock() {
    reset(managementService);
  }

  @Test
  void regeneratesRecoveryCodesAndDisablesCaching() throws Exception {
    List<String> recoveryCodes =
        List.of(
            "new-code-01",
            "new-code-02",
            "new-code-03",
            "new-code-04",
            "new-code-05",
            "new-code-06",
            "new-code-07",
            "new-code-08",
            "new-code-09",
            "new-code-10");
    when(managementService.regenerate(USER_ID, "current-password", "123456"))
        .thenReturn(recoveryCodes);

    mockMvc
        .perform(
            post("/api/auth/totp/recovery-codes/regenerate")
                .with(authenticatedAccount())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"current-password\",\"code\":\"123456\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.recoveryCodes.length()").value(10))
        .andExpect(jsonPath("$.recoveryCodes[0]").value("new-code-01"))
        .andExpect(header().string("Cache-Control", "no-store"));

    verify(managementService).regenerate(USER_ID, "current-password", "123456");
  }

  @Test
  void rejectsMalformedMfaCodeBeforeCallingService() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/totp/recovery-codes/regenerate")
                .with(authenticatedAccount())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"current-password\",\"code\":\"bad\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.fieldErrors.code").exists());

    verifyNoInteractions(managementService);
  }

  @Test
  void rejectsUnauthenticatedRequest() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/totp/recovery-codes/regenerate")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"current-password\",\"code\":\"123456\"}"))
        .andExpect(status().isForbidden());

    verifyNoInteractions(managementService);
  }

  @Test
  void rejectsRequestWithoutCsrfToken() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/totp/recovery-codes/regenerate")
                .with(authenticatedAccount())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"current-password\",\"code\":\"123456\"}"))
        .andExpect(status().isForbidden());

    verifyNoInteractions(managementService);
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
    RecoveryCodeManagementService recoveryCodeManagementService() {
      return mock(RecoveryCodeManagementService.class);
    }
  }
}
