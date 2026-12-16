package com.example.rafiq.auth.service.google;

import com.example.rafiq.auth.api.request.SignupRequest;
import com.example.rafiq.auth.persistence.DatabaseConstraints;
import com.example.rafiq.auth.persistence.entity.AccountProviderIdentityEntity;
import com.example.rafiq.auth.persistence.repository.AccountProviderIdentityRepository;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.service.account.InvalidCredentialException;
import com.example.rafiq.auth.service.account.LoginService;
import com.example.rafiq.auth.service.session.BrowserLoginSession;
import com.example.rafiq.auth.service.session.Outcome;
import com.example.rafiq.auth.service.session.PrimaryProof;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Validator;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
  private final LoginService loginService;
  private final BrowserLoginSession browserLoginSession;
  private final URI frontendOrigin;
  private final URI authorizationUrl;

  public GoogleSignupFlow(
      AccountProviderIdentityRepository identities,
      ApplicationUserRepository users,
      Validator validator,
      LoginService loginService,
      BrowserLoginSession browserLoginSession,
      @Value("${rafiq.auth.google.frontend-origin}") URI frontendOrigin,
      @Value("${spring.security.oauth2.client.registration.google.redirect-uri}") URI callbackUrl) {
    this.identities = identities;
    this.users = users;
    this.validator = validator;
    this.loginService = loginService;
    this.browserLoginSession = browserLoginSession;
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

    // The subject is Google’s stable account identifier.Looking it up first lets Rafiq recognize an
    // existing link even if the Google email has changed.
    // The subject lookup comes first so Rafiq can recognize a previously linked Google identity
    // even if its email changed.
    var identity = identities.findByProviderAndProviderSubject(PROVIDER, user.getSubject());

    // link exists,continue signing in
    if (identity.isPresent()) {

      // userId comes from the saved link
      var userId = identity.orElseThrow().getApplicationUser().getId();
      Outcome outcome;
      try {
        // The result decides where the browser goes
        outcome =
            browserLoginSession.begin(
                // applies the same MFA policy as password sign-in
                () -> loginService.loginVerifiedGoogleAccount(userId),
                PrimaryProof.GOOGLE,
                request,
                response);
      } catch (InvalidCredentialException exception) {
        handleFailure(request, response);
        return;
      }

      String path =
          switch (outcome) {
            // A full Rafiq session was created
            case AUTHENTICATED -> "/resources";

            // The account has active MFA
            case MFA_REQUIRED -> "/login/mfa";

            // The account is an admin that still needs MFA setup
            case MFA_ENROLLMENT_REQUIRED -> "/login/mfa/enrollment?google=continue";
          };
      response.sendRedirect(frontendOrigin.resolve(path).toString());
      return;
    }
    // there’s no link,check the verified email
    // get the email
    String email = user.getEmail().trim();
    var existing = users.findByCanonicalEmail(email.toLowerCase(Locale.ROOT));

    // The email belongs to an existing Rafiq account.The callback stores a short-lived claim tied
    // to that account’s ID,
    // then redirects to /login?google=existing. The user signs in to Rafiq, completes MFA if
    // required, and explicitly clicks Link Google account.
    // If there’s no subject match but the email already belongs to a Rafiq account, the browser
    // goes to the same password sign-in page.
    if (existing.isPresent()) {
      GoogleSignupClaim.store(
          request,
          new GoogleSignupClaim(
              email,
              user.getSubject(),
              Instant.now().plus(CLAIM_LIFETIME),
              existing.orElseThrow().getId(),
              false));
      response.sendRedirect(frontendOrigin.resolve("/login?google=existing").toString());
      return;
    }

    // check the email against the existing signup validation rules
    if (!validator.validateValue(SignupRequest.class, "email", email).isEmpty()) {
      log.warn("Google signup email did not meet Rafiq signup requirements");
      handleFailure(request, response);
      return;
    }

    // The email is new to Rafiq.
    // he handler saves a short-lived claim and redirects:
    // the handler saves a short-lived claim and redirects:
    GoogleSignupClaim.store(
        request,
        new GoogleSignupClaim(email, user.getSubject(), Instant.now().plus(CLAIM_LIFETIME)));
    response.sendRedirect(frontendOrigin.resolve("/signup?google=continue").toString());
  }

  @Transactional
  public boolean linkExistingAccount(UUID authenticatedUserId, GoogleSignupClaim claim) {

    var user = users.findById(authenticatedUserId).orElseThrow(InvalidCredentialException::new);

    // check that the temporary claim is still valid
    if (!claim.permitsLink(user.getId(), user.getCanonicalEmail(), Instant.now())) {
      return false;
    }

    var existing = identities.findByProviderAndProviderSubject(PROVIDER, claim.subject());

    // check that the signed-in user is the account the claim was issued for, and that local sign-in
    // has completed.
    if (existing.isPresent()) {
      if (!user.getId().equals(existing.orElseThrow().getApplicationUser().getId())) {
        throw new GoogleIdentityAlreadyLinkedException();
      }
      return true;
    }

    try {

      // save the Google subject against that account in a database transaction
      identities.saveAndFlush(new AccountProviderIdentityEntity(user, PROVIDER, claim.subject()));
    } catch (DataIntegrityViolationException exception) {
      if ("unique_account_provider_identity".equals(DatabaseConstraints.nameOf(exception))) {
        throw new GoogleIdentityAlreadyLinkedException();
      }
      throw exception;
    }
    return true;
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
