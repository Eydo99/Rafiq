package com.example.rafiq.auth.config;

import com.example.rafiq.config.ProductionFrontendConfig;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

// SecurityConfig creates the rules Spring Security applies to every HTTP request
@Configuration
@EnableWebSecurity
public class SecurityConfig {

  // saves the signed-in identity in the session, so Spring Security can recognize the user on later
  // requests
  /*
  HttpSessionSecurityContextRepository stores the SecurityContext in the server-side HTTP session.
  Later, the browser sends its session cookie, and Spring Security uses it to find that session and load the saved context.
   */
  @Bean
  SecurityContextRepository securityContextRepository() {
    return new HttpSessionSecurityContextRepository();
  }

  // protects the session when the user signs in, by rotating its ID.
  /*
  ChangeSessionIdAuthenticationStrategy changes the current session ID when authentication succeeds.
  That helps prevent session fixation, where an attacker tries to get a user to sign in using a session ID
   the attacker already knows. It doesn’t store who the user is; that’s the repository’s job.
  */
  @Bean
  SessionAuthenticationStrategy sessionAuthenticationStrategy() {
    return new ChangeSessionIdAuthenticationStrategy();
  }

  // SecurityFilterChain runs before the request reaches a controller.
  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      SecurityContextRepository securityContextRepository,
      Environment environment)
      throws Exception {
    return http

        /*
        This says:
        - Signup, password login, login MFA verification, admin MFA enrollment, and CSRF-token retrieval can start without a signed-in session.
        - Every other request requires authentication.
         */
        .authorizeHttpRequests(
            authorize -> {
              if (environment.acceptsProfiles(Profiles.of("prod"))) {
                authorize
                    .requestMatchers(HttpMethod.GET, ProductionFrontendConfig.PAGE_PATHS)
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.GET,
                        "/index.html",
                        "/static/**",
                        "/brand/**",
                        "/characters/**",
                        "/favicon.ico",
                        "/logo192.png",
                        "/logo512.png",
                        "/manifest.json",
                        "/privacy.html",
                        "/pdf.worker.min.js",
                        "/rafiq-mark-dark.png",
                        "/robots.txt")
                    .permitAll();
              }
              authorize
                  .requestMatchers(
                      HttpMethod.GET,
                      "/api/auth/csrf",
                      "/api/auth/signup/google",
                      "/api/v1/planner/ics/*")
                  .permitAll()
                  .requestMatchers(
                      HttpMethod.POST,
                      "/api/auth/signup",
                      "/api/auth/signup/resend",
                      "/api/auth/signup/verify",
                      "/api/auth/login",
                      "/api/auth/login/mfa/verify",
                      "/api/auth/login/mfa/enrollment/start",
                      "/api/auth/login/mfa/enrollment/start/google",
                      "/api/auth/login/mfa/enrollment/confirm")
                  .permitAll()
                  .anyRequest()
                  .authenticated();
            })

        /*
        This keeps Spring Security’s default CSRF protection enabled. CSRF protection requires a valid token
        on state-changing requests made using the session cookie, helping prevent another site from making
        unwanted requests as a signed-in user.
         */
        .csrf(Customizer.withDefaults())
        .exceptionHandling(
            errors ->
                errors.authenticationEntryPoint(
                    (request, response, cause) -> {
                      String path =
                          request.getRequestURI().substring(request.getContextPath().length());
                      boolean workspaceRequest =
                          path.equals("/api/auth/session")
                              || path.startsWith("/api/v1/resources/")
                              || path.startsWith("/api/v1/dashboard/")
                              || path.startsWith("/api/v1/planner/")
                              || path.startsWith("/api/v1/courses/")
                              || path.equals("/api/v1/academic-classes")
                              || path.startsWith("/api/v1/academic-classes/")
                              || path.startsWith("/api/v1/admin/")
                              || path.equals("/api/v1/classes")
                              || path.startsWith("/api/v1/classes/")
                              || path.equals("/api/v1/projects")
                              || path.startsWith("/api/v1/projects/")
                              || path.startsWith("/api/resources/");
                      response.setStatus(
                          workspaceRequest
                              ? HttpServletResponse.SC_UNAUTHORIZED
                              : HttpServletResponse.SC_FORBIDDEN);
                    }))

        /*
        When authentication succeeds, Spring can change the session ID while preserving the session.
        This helps prevent session fixation, where someone tries to make a user authenticate using
        a session ID the attacker already knows
         */
        .sessionManagement(
            session ->
                session.sessionFixation(sessionFixation -> sessionFixation.changeSessionId()))

        /*
        This configures logout to:
        1. Accept POST /api/auth/logout.
        2. Invalidate the server-side session.
        3. Clear the current authentication.
        4. Tell the browser to delete the JSESSIONID cookie.
        5. Return 204 No Content instead of redirecting to an HTML page.
        Because CSRF is enabled, the logout POST must include a valid CSRF token
         */
        .logout(
            logout ->
                logout
                    .logoutUrl("/api/auth/logout")
                    .invalidateHttpSession(true)
                    .clearAuthentication(true)
                    .deleteCookies("JSESSIONID")
                    .logoutSuccessHandler(
                        (request, response, authentication) ->
                            response.setStatus(HttpServletResponse.SC_NO_CONTENT)))

        // This connects the repository to Spring Security’s request processing
        .securityContext(context -> context.securityContextRepository(securityContextRepository))
        /*
        This finishes the configuration and gives Spring the SecurityFilterChain bean.
        The filter chain runs before your controllers, so a protected request without
        an authenticated session is rejected before it reaches its controller.
         */

        .build();
  }
}
