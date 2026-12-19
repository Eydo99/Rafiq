package com.example.rafiq.auth.config;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.auth.controller.signup.GoogleSignupController;
import com.example.rafiq.auth.persistence.repository.AccountProviderIdentityRepository;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.service.account.LoginService;
import com.example.rafiq.auth.service.google.GoogleSignupFlow;
import com.example.rafiq.auth.service.session.BrowserLoginSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.security.oauth2.client.autoconfigure.OAuth2ClientAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(GoogleSignupController.class)
@Import({
  GoogleOAuthConfig.class,
  GoogleSignupFlow.class,
  SecurityConfig.class,
  BrowserLoginSession.class
})
@ImportAutoConfiguration(OAuth2ClientAutoConfiguration.class)
@ActiveProfiles("google")
@TestPropertySource(
    properties = {"GOOGLE_CLIENT_ID=test-client", "GOOGLE_CLIENT_SECRET=test-secret"})
class GoogleOAuthSecurityTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private AccountProviderIdentityRepository identities;
  @MockitoBean private ApplicationUserRepository users;
  @MockitoBean private LoginService loginService;

  @Test
  void authorizationUsesOidcStateNonceAndPkce() throws Exception {
    mvc.perform(get(GoogleSignupFlow.AUTHORIZATION_PATH))
        .andExpect(status().is3xxRedirection())
        .andExpect(
            header()
                .string(
                    "Location",
                    allOf(
                        startsWith("https://accounts.google.com/"),
                        containsString("state="),
                        containsString("nonce="),
                        containsString("code_challenge_method=S256"))));
  }

  @Test
  void callbackWithoutValidStateCannotCreateSessionOrSignupClaim() throws Exception {
    var session = new MockHttpSession();
    mvc.perform(
            get(GoogleSignupFlow.CALLBACK_PATH)
                .session(session)
                .param("code", "unused")
                .param("state", "invalid"))
        .andExpect(redirectedUrl("http://localhost:3000/login?google=unavailable"));
    mvc.perform(get("/api/auth/signup/google").session(session))
        .andExpect(status().isOk())
        .andExpect(header().string("Cache-Control", "no-store"))
        .andExpect(jsonPath("$.email").isEmpty());
    mvc.perform(get("/api/auth/session").session(session)).andExpect(status().isUnauthorized());
  }
}
