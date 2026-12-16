package com.example.rafiq.auth.service.google;

import com.example.rafiq.auth.api.request.SignupRequest;
import com.example.rafiq.auth.persistence.repository.AccountProviderIdentityRepository;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Validator;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientResponseException;

// decides what Rafiq should do with the Google identity Spring validated.
@Service
@Profile("google")
public class GoogleSignupFlow {

  public static final String PROVIDER = "GOOGLE";
  public static final String AUTHORIZATION_PATH = "/oauth2/authorization/google";
  public static final String CALLBACK_PATH = "/login/oauth2/code/google";
  private static final Logger log = LoggerFactory.getLogger(GoogleSignupFlow.class);
  private static final Duration CLAIM_LIFETIME = Duration.ofMinutes(15);

  private final AccountProviderIdentityRepository identities;
  private final ApplicationUserRepository users;
  private final Validator validator;
  private final URI frontendOrigin;
  private final URI authorizationUrl;

  public GoogleSignupFlow(
      AccountProviderIdentityRepository identities,
      ApplicationUserRepository users,
      Validator validator,
      @Value("${rafiq.auth.google.frontend-origin}") URI frontendOrigin,
      @Value("${spring.security.oauth2.client.registration.google.redirect-uri}") URI callbackUrl) {
    this.identities = identities;
    this.users = users;
    this.validator = validator;
    this.frontendOrigin = frontendOrigin;
    this.authorizationUrl = callbackUrl.resolve(AUTHORIZATION_PATH);
  }

  public URI authorizationUrl() {
    return authorizationUrl;
  }

  public void handleSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException {

    // clear any earlier Google signup claim from the browser session.
    GoogleSignupClaim.clear(request);

    // check that the authentication came from the google client,the principal is an OidcUser
    // ,Google marked the email as verified,the identity includes a usable subject and an email.
    if (!(authentication instanceof OAuth2AuthenticationToken token)
        || !"google".equals(token.getAuthorizedClientRegistrationId())
        || !(token.getPrincipal() instanceof OidcUser user)
        || !Boolean.TRUE.equals(user.getEmailVerified())

        // The subject is Google’s stable identifier for the user.Rafiq uses it to look up an
        // identity link.
        || user.getSubject() == null
        || user.getSubject().isBlank()
        || user.getSubject().length() > 255

        // he email is what Rafiq prefills and asks the user to verify with its own code.
        || user.getEmail() == null) {
      log.warn("Google signup callback did not include a verified email and valid subject");
      handleFailure(request, response);
      return;
    }

    // get the email
    String email = user.getEmail().trim();

    // The subject lookup comes first so Rafiq can recognize a previously linked Google identity
    // even if its email changed.
    // If there’s no subject match but the email already belongs to a Rafiq account, the browser
    // goes to the same password sign-in page.
    if (identities.findByProviderAndProviderSubject(PROVIDER, user.getSubject()).isPresent()
        || users.existsByCanonicalEmail(email.toLowerCase(Locale.ROOT))) {
      response.sendRedirect(frontendOrigin.resolve("/login?google=existing").toString());
      return;
    }

    // check the email against the existing signup validation rules
    if (!validator.validateValue(SignupRequest.class, "email", email).isEmpty()) {
      log.warn("Google signup email did not meet Rafiq signup requirements");
      handleFailure(request, response);
      return;
    }

    // he handler saves a short-lived claim and redirects:
    GoogleSignupClaim.store(
        request,
        new GoogleSignupClaim(email, user.getSubject(), Instant.now().plus(CLAIM_LIFETIME)));
    response.sendRedirect(frontendOrigin.resolve("/signup?google=continue").toString());
  }

  public void handleOAuthFailure(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException {
    String code =
        exception instanceof OAuth2AuthenticationException oauth
            ? oauth.getError().getErrorCode()
            : "";
    // OAuth errors may include provider or request data. Log only known error codes.
    String reason =
        switch (code) {
          case "access_denied",
              "authorization_request_not_found",
              "invalid_state_parameter",
              "invalid_client",
              "invalid_grant",
              "invalid_token_response",
              "invalid_id_token",
              "invalid_nonce",
              "invalid_user_info_response",
              "server_error",
              "temporarily_unavailable" ->
              code;
          default -> "unclassified";
        };
    Throwable cause = NestedExceptionUtils.getMostSpecificCause(exception);
    if (cause instanceof RestClientResponseException http) {
      log.warn("Google OAuth callback failed ({}, HTTP {})", reason, http.getStatusCode().value());
    } else {
      log.warn("Google OAuth callback failed ({}, {})", reason, cause.getClass().getSimpleName());
    }
    handleFailure(request, response);
  }

  public void handleFailure(HttpServletRequest request, HttpServletResponse response)
      throws IOException {

    // If the callback fails or the email is ineligible for signup.clear the temporary claim and
    // redirects to /login?google=unavailable.
    GoogleSignupClaim.clear(request);
    response.sendRedirect(frontendOrigin.resolve("/login?google=unavailable").toString());
  }
}
