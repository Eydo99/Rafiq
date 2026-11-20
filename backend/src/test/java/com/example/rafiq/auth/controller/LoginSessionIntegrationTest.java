package com.example.rafiq.auth.controller;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.auth.config.SecurityConfig;
import com.example.rafiq.auth.service.AuthenticatedAccount;
import com.example.rafiq.auth.service.LoginService;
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
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(LoginController.class)
@Import({
  SecurityConfig.class,
  LoginSessionIntegrationTest.TestLoginConfiguration.class,
  LoginSessionIntegrationTest.ProtectedRouteProbe.class
})
class LoginSessionIntegrationTest {

  private static final AuthenticatedAccount TEST_ACCOUNT =
      new AuthenticatedAccount(
          UUID.fromString("9b68a55a-b1ac-44a6-8929-22444591e34c"), "student_1", Set.of("STUDENT"));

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

      return new LoginService(null, null, harmlessTestEncoder) {
        @Override
        public AuthenticatedAccount login(String email, String password) {
          return TEST_ACCOUNT;
        }
      };
    }
  }

  @RestController
  static class ProtectedRouteProbe {

    @GetMapping("/api/test/protected")
    ResponseEntity<String> protectedRoute(Authentication authentication) {
      AuthenticatedAccount account = (AuthenticatedAccount) authentication.getPrincipal();
      return ResponseEntity.ok(account.getUsername());
    }
  }
}
