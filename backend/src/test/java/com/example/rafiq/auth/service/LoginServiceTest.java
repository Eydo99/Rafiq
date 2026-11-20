package com.example.rafiq.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.PasswordCredentialEntity;
import com.example.rafiq.auth.persistence.PasswordCredentialRepository;
import com.example.rafiq.auth.persistence.RoleEntity;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class LoginServiceTest {

  private static final UUID USER_ID = UUID.fromString("6d9d3c31-412b-4f34-8fac-bb1e29f620ea");
  private static final String PASSWORD_HASH = "{bcrypt}stored-password-hash";
  private static final String DUMMY_PASSWORD_HASH = "{bcrypt}dummy-password-hash";

  private ApplicationUserRepository userRepository;
  private PasswordCredentialRepository passwordCredentialRepository;
  private PasswordEncoder passwordEncoder;
  private LoginService loginService;

  @BeforeEach
  void setUp() {
    userRepository = mock(ApplicationUserRepository.class);
    passwordCredentialRepository = mock(PasswordCredentialRepository.class);
    passwordEncoder = mock(PasswordEncoder.class);
    when(passwordEncoder.encode(anyString())).thenReturn(DUMMY_PASSWORD_HASH);
    loginService = new LoginService(userRepository, passwordCredentialRepository, passwordEncoder);
  }

  @Test
  void returnsAuthenticatedAccountWhenEmailAndPasswordAreCorrect() {
    ApplicationUserEntity user = mock(ApplicationUserEntity.class);
    PasswordCredentialEntity credential = mock(PasswordCredentialEntity.class);
    when(user.getId()).thenReturn(USER_ID);
    when(user.getUsername()).thenReturn("student_1");
    when(user.getRoles()).thenReturn(Set.of(new RoleEntity("STUDENT")));
    when(credential.getPasswordHash()).thenReturn(PASSWORD_HASH);
    when(userRepository.findByCanonicalEmail("student@example.edu")).thenReturn(Optional.of(user));
    when(passwordCredentialRepository.findByUserId(USER_ID)).thenReturn(Optional.of(credential));
    when(passwordEncoder.matches("correct-password", PASSWORD_HASH)).thenReturn(true);

    AuthenticatedAccount authenticatedAccount =
        loginService.login(" Student@Example.edu ", "correct-password");

    assertEquals(USER_ID, authenticatedAccount.getUserId());
    assertEquals("student_1", authenticatedAccount.getUsername());
    assertEquals(Set.of("STUDENT"), authenticatedAccount.getRoleCodes());
    verify(userRepository).findByCanonicalEmail("student@example.edu");
    verify(passwordEncoder).matches("correct-password", PASSWORD_HASH);
  }

  @Test
  void rejectsIncorrectPassword() {
    ApplicationUserEntity user = mock(ApplicationUserEntity.class);
    PasswordCredentialEntity credential = mock(PasswordCredentialEntity.class);
    when(user.getId()).thenReturn(USER_ID);
    when(credential.getPasswordHash()).thenReturn(PASSWORD_HASH);
    when(userRepository.findByCanonicalEmail("student@example.edu")).thenReturn(Optional.of(user));
    when(passwordCredentialRepository.findByUserId(USER_ID)).thenReturn(Optional.of(credential));
    when(passwordEncoder.matches("wrong-password", PASSWORD_HASH)).thenReturn(false);

    InvalidCredentialException exception =
        assertThrows(
            InvalidCredentialException.class,
            () -> loginService.login("student@example.edu", "wrong-password"));

    assertEquals("Email or password are not correct", exception.getMessage());
  }

  @Test
  void rejectsUnknownEmailWithSamePublicFailure() {
    when(userRepository.findByCanonicalEmail("unknown@example.edu")).thenReturn(Optional.empty());

    InvalidCredentialException exception =
        assertThrows(
            InvalidCredentialException.class,
            () -> loginService.login("unknown@example.edu", "any-password"));

    assertEquals("Email or password are not correct", exception.getMessage());
    verify(passwordEncoder).matches("any-password", DUMMY_PASSWORD_HASH);
  }

  @Test
  void rejectsAccountWithoutPasswordCredentialWithSamePublicFailure() {
    ApplicationUserEntity user = mock(ApplicationUserEntity.class);
    when(user.getId()).thenReturn(USER_ID);
    when(userRepository.findByCanonicalEmail("student@example.edu")).thenReturn(Optional.of(user));
    when(passwordCredentialRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

    InvalidCredentialException exception =
        assertThrows(
            InvalidCredentialException.class,
            () -> loginService.login("student@example.edu", "any-password"));

    assertEquals("Email or password are not correct", exception.getMessage());
    verify(passwordEncoder).matches("any-password", DUMMY_PASSWORD_HASH);
  }
}
