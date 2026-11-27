package com.example.rafiq.auth.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.auth.controller.signup.SignUpController;
import com.example.rafiq.auth.service.account.SignUpService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SignUpController.class)
@Import({SecurityConfig.class, SecurityConfigTest.StubServiceConfiguration.class})
class SecurityConfigTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void permitsAnonymousSignupWhenCsrfTokenIsProvided() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/signup")
                .with(csrf())
                .contentType("application/json")
                .content(
                    """
                    {
                      "email": "student@example.edu",
                      "password": "a-long-passphrase",
                      "username": "student_1"
                    }
                    """))
        .andExpect(status().isOk());
  }

  @Test
  void rejectsAnonymousSignupWithoutCsrfToken() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/signup")
                .contentType("application/json")
                .content(
                    """
                    {
                      "email": "student@example.edu",
                      "password": "a-long-passphrase",
                      "username": "student_1"
                    }
                    """))
        .andExpect(status().isForbidden());
  }

  @Test
  void rejectsAnonymousRequestToProtectedRoute() throws Exception {
    mockMvc.perform(get("/api/test/protected")).andExpect(status().isForbidden());
  }

  @Test
  void logoutRequiresCsrfToken() throws Exception {
    MockHttpSession session = new MockHttpSession();

    mockMvc.perform(post("/api/auth/logout").session(session)).andExpect(status().isForbidden());

    assertFalse(session.isInvalid());
  }

  @Test
  @WithMockUser
  void logoutWithCsrfTokenInvalidatesSession() throws Exception {
    MockHttpSession session = new MockHttpSession();

    mockMvc
        .perform(post("/api/auth/logout").session(session).with(csrf()))
        .andExpect(status().isNoContent())
        .andExpect(cookie().maxAge("JSESSIONID", 0));

    assertTrue(session.isInvalid());
  }

  @TestConfiguration
  static class StubServiceConfiguration {

    @Bean
    SignUpService signUpService() {
      return new SignUpService(null, null) {
        @Override
        public void register(String email, String password, String username) {
          // This test verifies the security filter chain, not signup persistence.
        }
      };
    }
  }
}
