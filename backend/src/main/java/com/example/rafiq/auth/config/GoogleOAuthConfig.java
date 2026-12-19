package com.example.rafiq.auth.config;

import com.example.rafiq.auth.service.google.GoogleSignupFlow;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.NullSecurityContextRepository;

// Configures the Google OAuth routes and keeps the callback from establishing a Rafiq login
// session.
@Configuration(
    proxyBeanMethods =
        false) // let Spring register the security filter chain defined in this class.
@Profile("google") // makes that chain available only when the backend runs with the google profile
public class GoogleOAuthConfig {

  // Spring tries this chain first because of @Order(1)
  @Bean
  @Order(1)
  SecurityFilterChain googleOAuthFilterChain(HttpSecurity http, GoogleSignupFlow google)
      throws Exception {
    return http
        // GoogleSignupFlow.AUTHORIZATION_PATH:starts the flow and redirects the browser to Google.
        // GoogleSignupFlow.CALLBACK_PATH:GoogleSignupFlow.CALLBACK_PATH)
        .securityMatcher(GoogleSignupFlow.AUTHORIZATION_PATH, GoogleSignupFlow.CALLBACK_PATH)

        // permitAll() lets a signed-out visitor reach those two routes.Spring still checks the
        // OAuth response,
        // including whether the returned state matches the request it started.Other requests
        // continue through the regular security config
        .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())

        // Spring can use the validated Google identity during the callback,while the callback saves
        // no authenticated Rafiq session
        .securityContext(
            context -> context.securityContextRepository(new NullSecurityContextRepository()))

        // Disabling the request cache leaves the final redirect to our handlers.
        .requestCache(cache -> cache.disable())

        // Spring handles the OAuth exchange and OpenID Connect validation
        .oauth2Login(
            oauth ->
                oauth
                    .loginPage(GoogleSignupFlow.AUTHORIZATION_PATH)
                    .authorizedClientService(new DiscardedGoogleTokens())

                    // On success, it passes the validated identity to google.handleSuccess()
                    // where Rafiq checks the email and decides where to redirect.
                    .successHandler(google::handleSuccess)

                    // On failure,google.handleFailure() sends the browser back to sign-in with a
                    // generic message.
                    .failureHandler(google::handleOAuthFailure))
        .build();
  }

  // The callback uses the validated identity.This flow never calls Google APIs with its tokens.
  private static final class DiscardedGoogleTokens implements OAuth2AuthorizedClientService {
    @Override
    public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(
        String clientRegistrationId, String principalName) {
      return null;
    }

    @Override
    public void saveAuthorizedClient(
        OAuth2AuthorizedClient authorizedClient, Authentication principal) {}

    @Override
    public void removeAuthorizedClient(String clientRegistrationId, String principalName) {}
  }
}
