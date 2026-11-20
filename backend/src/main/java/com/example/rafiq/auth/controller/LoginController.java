package com.example.rafiq.auth.controller;

import com.example.rafiq.auth.api.LoginRequest;
import com.example.rafiq.auth.service.AuthenticatedAccount;
import com.example.rafiq.auth.service.LoginService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class LoginController {

  private final LoginService loginService;
  private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
  private final SecurityContextRepository securityContextRepository;

  public LoginController(
      LoginService loginService,
      SessionAuthenticationStrategy sessionAuthenticationStrategy,
      SecurityContextRepository securityContextRepository) {
    this.loginService = loginService;
    this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
    this.securityContextRepository = securityContextRepository;
  }

  @PostMapping("/login")
  public ResponseEntity<Void> login(
      @Valid @RequestBody LoginRequest loginRequest,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {

    AuthenticatedAccount account =
        loginService.login(loginRequest.getEmail(), loginRequest.getPassword());

    var authorities =
        account.getRoleCodes().stream()
            .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
            .toList();

    // it creates an authenticated token
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(account, null, authorities);

    // That rotates the session ID for this custom controller login.
    sessionAuthenticationStrategy.onAuthentication(authentication, servletRequest, servletResponse);

    /*
    SecurityContextHolder makes the identity available to Spring Security during this request.
    The repository call saves that identity in the session for future requests:
     */
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);
    securityContextRepository.saveContext(context, servletRequest, servletResponse);

    /*
    The browser keeps the session cookie; the server keeps the security context.
    The controller returns 204 No Content, without putting a password, hash, or session ID in the response body.
     */
    return ResponseEntity.noContent().build();
  }
}
