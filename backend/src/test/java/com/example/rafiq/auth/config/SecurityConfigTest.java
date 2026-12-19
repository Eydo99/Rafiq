package com.example.rafiq.auth.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.auth.controller.signup.SignUpController;
import com.example.rafiq.auth.service.google.GoogleSignupClaim;
import com.example.rafiq.auth.service.signup.ConfirmSignupService;
import com.example.rafiq.auth.service.signup.Outcome;
import com.example.rafiq.auth.service.signup.SignupOtpDeliveryService;
import java.util.Optional;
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
                      "email": "student@gmail.com",
                      "password": "StrongPass1!",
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
                      "email": "student@gmail.com",
                      "password": "StrongPass1!",
                      "username": "student_1"
                    }
                    """))
        .andExpect(status().isForbidden());
  }

  @Test
  void permitsAnonymousResendAndVerificationWithCsrf() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/signup/resend")
                .with(csrf())
                .contentType("application/json")
                .content(
                    """
                    {"email":"student@gmail.com"}
                    """))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            post("/api/auth/signup/verify")
                .with(csrf())
                .contentType("application/json")
                .content(
                    """
                    {"email":"student@gmail.com","code":"012345"}
                    """))
        .andExpect(status().isNoContent());
  }

  @Test
  void rejectsResendAndVerificationWithoutCsrf() throws Exception {
    mockMvc.perform(post("/api/auth/signup/resend")).andExpect(status().isForbidden());
    mockMvc.perform(post("/api/auth/signup/verify")).andExpect(status().isForbidden());
  }

  @Test
  void rejectsInvalidVerificationCodeFormat() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/signup/verify")
                .with(csrf())
                .contentType("application/json")
                .content(
                    """
                    {"email":"student@gmail.com","code":"12345"}
                    """))
        .andExpect(status().isBadRequest());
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
    SignupOtpDeliveryService signupOtpDeliveryService() {
      return new SignupOtpDeliveryService(null, null, null) {
        @Override
        public Outcome startAndSend(
            String email,
            String username,
            String password,
            Optional<GoogleSignupClaim> googleClaim) {
          return Outcome.SENT;
        }

        @Override
        public Outcome resendAndSend(String email) {
          return Outcome.SENT;
        }
      };
    }

    @Bean
    ConfirmSignupService confirmSignupService() {
      return new ConfirmSignupService(null, null, null, null, null) {
        @Override
        public boolean confirm(String email, String code) {
          return true;
        }
      };
    }
  }
}
