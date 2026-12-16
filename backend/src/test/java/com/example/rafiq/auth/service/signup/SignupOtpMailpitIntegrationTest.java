package com.example.rafiq.auth.service.signup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.auth.persistence.repository.AccountProviderIdentityRepository;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.PendingSignupRepository;
import com.example.rafiq.auth.persistence.repository.SignupOtpSendRepository;
import com.example.rafiq.auth.service.account.SignupAccountWriter;
import com.example.rafiq.auth.service.google.GoogleSignupFlow;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@EnabledIfEnvironmentVariable(named = "RUN_MAILPIT_TEST", matches = "true")
@SpringBootTest(
    properties = {
      "SIGNUP_OTP_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
      "MFA_ENCRYPTION_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
      "GOOGLE_CLIENT_ID=mailpit-test-client",
      "GOOGLE_CLIENT_SECRET=mailpit-test-secret",
      "GOOGLE_REDIRECT_URI=http://localhost:8080/login/oauth2/code/google",
      "GOOGLE_FRONTEND_ORIGIN=http://localhost:3000"
    })
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "mailpit", "google"})
class SignupOtpMailpitIntegrationTest {

  @Autowired private MockMvc mvc;
  @Autowired private ApplicationUserRepository users;
  @Autowired private AccountProviderIdentityRepository identities;
  @Autowired private GoogleSignupFlow google;
  @Autowired private SignupAccountWriter accountWriter;
  @Autowired private PendingSignupRepository pendingSignups;
  @Autowired private SignupOtpSendRepository sends;
  @Autowired private JdbcTemplate jdbc;

  @Test
  void publicSignupSendsAndReplacesCodeBeforeCreatingAccount() throws Exception {
    String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    String email = "mailpit-" + suffix + "@gmail.com";
    String signup =
        """
        {"email":"%s","username":"mailpit_%s","password":"MailpitExample1!"}
        """
            .formatted(email, suffix);
    String resend =
        """
        {"email":"%s"}
        """
            .formatted(email);

    try {
      var start =
          post("/api/auth/signup").with(csrf()).contentType("application/json").content(signup);
      mvc.perform(start).andExpect(status().isOk());
      assertTrue(pendingSignups.findByCanonicalEmail(email).isPresent());
      assertFalse(users.existsByCanonicalEmail(email));
      mvc.perform(start).andExpect(status().isOk());
      assertFalse(sends.findFirstByCanonicalEmailOrderBySentAtDesc(email).orElseThrow().isResend());

      mvc.perform(
              post("/api/auth/signup/resend")
                  .with(csrf())
                  .contentType("application/json")
                  .content(resend))
          .andExpect(status().isOk());
      var initialMessages = verificationMessageIds(email);
      assertEquals(1, initialMessages.size());
      String previousCode = readCode(initialMessages.getFirst());

      jdbc.update(
          "UPDATE signup_otp_send SET sent_at = sent_at - interval '61 seconds' "
              + "WHERE canonical_email = ?",
          email);

      mvc.perform(
              post("/api/auth/signup/resend")
                  .with(csrf())
                  .contentType("application/json")
                  .content(resend))
          .andExpect(status().isOk());
      assertTrue(sends.findFirstByCanonicalEmailOrderBySentAtDesc(email).orElseThrow().isResend());
      var messages = verificationMessageIds(email);
      assertEquals(2, messages.size());
      String replacementId =
          messages.stream().filter(id -> !initialMessages.contains(id)).findFirst().orElseThrow();
      String replacementCode = readCode(replacementId);

      mvc.perform(verifyRequest(email, previousCode)).andExpect(status().isBadRequest());
      assertFalse(users.existsByCanonicalEmail(email));
      mvc.perform(verifyRequest(email, replacementCode)).andExpect(status().isNoContent());
      assertTrue(users.existsByCanonicalEmail(email));
      assertTrue(pendingSignups.findByCanonicalEmail(email).isEmpty());
      mvc.perform(verifyRequest(email, replacementCode)).andExpect(status().isBadRequest());
    } finally {
      removeSignupRows(email);
    }
  }

  @Test
  void googleSignupPrefillsOnlyItsSessionAndLinksAfterMailpitVerification() throws Exception {
    String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    String email = "google-" + suffix + "@gmail.com";
    String subject = "google-subject-" + suffix;
    var session = new MockHttpSession();
    try {
      var callbackResponse = completeGoogleCallback(session, email, subject);

      assertEquals(
          "http://localhost:3000/signup?google=continue", callbackResponse.getRedirectedUrl());
      mvc.perform(get("/api/auth/signup/google").session(session))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.email").value(email))
          .andExpect(jsonPath("$.subject").doesNotHaveJsonPath());
      mvc.perform(get("/api/auth/signup/google"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.email").isEmpty());
      mvc.perform(get("/api/auth/session").session(session)).andExpect(status().isUnauthorized());

      mvc.perform(
              post("/api/auth/signup")
                  .session(session)
                  .with(csrf())
                  .contentType("application/json")
                  .content(
                      """
                      {"email":"%s","username":"google_%s","password":"MailpitExample1!"}
                      """
                          .formatted(email, suffix)))
          .andExpect(status().isOk());
      assertFalse(users.existsByCanonicalEmail(email));
      assertTrue(
          identities
              .findByProviderAndProviderSubject(GoogleSignupFlow.PROVIDER, subject)
              .isEmpty());

      var messages = verificationMessageIds(email);
      assertEquals(1, messages.size());
      String code = readCode(messages.getFirst());
      mvc.perform(verifyRequest(email, code).session(session)).andExpect(status().isNoContent());

      var account = users.findByCanonicalEmail(email).orElseThrow();
      var identity =
          identities
              .findByProviderAndProviderSubject(GoogleSignupFlow.PROVIDER, subject)
              .orElseThrow();
      assertEquals(account.getId(), identity.getApplicationUser().getId());
      assertTrue(pendingSignups.findByCanonicalEmail(email).isEmpty());
      mvc.perform(get("/api/auth/session").session(session)).andExpect(status().isUnauthorized());
    } finally {
      removeSignupRows(email);
    }
  }

  @Test
  void existingAccountLinksOnlyAfterPasswordSignInAndExplicitConfirmation() throws Exception {
    String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    String email = "link-" + suffix + "@gmail.com";
    String subject = "google-link-" + suffix;
    String password = "MailpitExample1!";
    accountWriter.create(email, email, password, "link_" + suffix);
    var session = new MockHttpSession();

    try {
      var callback = completeGoogleCallback(session, email, subject);
      assertEquals("http://localhost:3000/login?google=existing", callback.getRedirectedUrl());
      mvc.perform(get("/api/auth/session").session(session)).andExpect(status().isUnauthorized());
      mvc.perform(post("/api/auth/google/link").session(session).with(csrf()))
          .andExpect(status().isForbidden());
      assertTrue(
          identities
              .findByProviderAndProviderSubject(GoogleSignupFlow.PROVIDER, subject)
              .isEmpty());

      mvc.perform(
              post("/api/auth/login")
                  .session(session)
                  .with(csrf())
                  .contentType("application/json")
                  .content(
                      """
                      {"email":"%s","password":"%s"}
                      """
                          .formatted(email, password)))
          .andExpect(status().isNoContent());
      assertTrue(
          identities
              .findByProviderAndProviderSubject(GoogleSignupFlow.PROVIDER, subject)
              .isEmpty());
      mvc.perform(post("/api/auth/google/link").session(session)).andExpect(status().isForbidden());
      mvc.perform(post("/api/auth/google/link").session(session).with(csrf()))
          .andExpect(status().isNoContent());
      mvc.perform(post("/api/auth/google/link").session(session).with(csrf()))
          .andExpect(status().isBadRequest());

      var user = users.findByCanonicalEmail(email).orElseThrow();
      var identity =
          identities
              .findByProviderAndProviderSubject(GoogleSignupFlow.PROVIDER, subject)
              .orElseThrow();
      assertEquals(user.getId(), identity.getApplicationUser().getId());

      var returningBrowser = new MockHttpSession();
      var returningCallback = completeGoogleCallback(returningBrowser, email, subject);
      assertEquals("http://localhost:3000/resources", returningCallback.getRedirectedUrl());
      mvc.perform(get("/api/auth/session").session(returningBrowser))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.userId").value(user.getId().toString()));
    } finally {
      removeSignupRows(email);
    }
  }

  private MockHttpServletResponse completeGoogleCallback(
      MockHttpSession session, String email, String subject) throws Exception {
    var request = new MockHttpServletRequest();
    request.setSession(session);
    var response = new MockHttpServletResponse();
    Instant now = Instant.now();
    var token =
        OidcIdToken.withTokenValue("verified-google-test-token")
            .issuedAt(now)
            .expiresAt(now.plusSeconds(600))
            .subject(subject)
            .claim("email", email)
            .claim("email_verified", true)
            .build();
    var authorities = List.of(new SimpleGrantedAuthority("OIDC_USER"));
    var principal = new DefaultOidcUser(authorities, token);
    try {
      google.handleSuccess(
          request, response, new OAuth2AuthenticationToken(principal, authorities, "google"));
    } finally {
      // A real callback runs inside the security filter chain, which clears this thread-local.
      org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }
    return response;
  }

  private void removeSignupRows(String email) {
    jdbc.update("DELETE FROM pending_signup WHERE canonical_email = ?", email);
    jdbc.update("DELETE FROM signup_otp_send WHERE canonical_email = ?", email);
    jdbc.update("DELETE FROM app_user WHERE canonical_email = ?", email);
  }

  private MockHttpServletRequestBuilder verifyRequest(String email, String code) {
    return post("/api/auth/signup/verify")
        .with(csrf())
        .contentType("application/json")
        .content(
            """
            {"email":"%s","code":"%s"}
            """
                .formatted(email, code));
  }

  private List<String> verificationMessageIds(String email) throws Exception {
    return JsonPath.parse(mailpitGet("messages"))
        .read(
            "$.messages[?(@.Subject == 'Your Rafiq verification code' && @.To[0].Address == '%s')].ID"
                .formatted(email));
  }

  private String readCode(String messageId) throws Exception {
    String body = JsonPath.read(mailpitGet("message/" + messageId), "$.Text");
    var matcher = Pattern.compile("verification code is ([0-9]{6})").matcher(body);
    assertTrue(matcher.find());
    return matcher.group(1);
  }

  private String mailpitGet(String path) throws Exception {
    try (HttpClient client =
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
      HttpRequest request =
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:8025/api/v1/" + path))
              .timeout(Duration.ofSeconds(5))
              .build();
      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      assertEquals(200, response.statusCode());
      return response.body();
    }
  }
}
