package com.example.rafiq.auth.service.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.entity.PasswordCredentialEntity;
import com.example.rafiq.auth.persistence.entity.RoleEntity;
import com.example.rafiq.auth.persistence.entity.TotpFactorEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.PasswordCredentialRepository;
import com.example.rafiq.auth.persistence.repository.TotpFactorRepository;
import com.example.rafiq.auth.service.mfa.challenge.MfaChallengeRequiredException;
import com.example.rafiq.auth.service.mfa.challenge.MfaEnrollmentRequiredException;
import java.time.Instant;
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
  private TotpFactorRepository totpFactorRepository;
  private PasswordEncoder passwordEncoder;
  private LoginService loginService;

  @BeforeEach
  void setUp() {
    userRepository = mock(ApplicationUserRepository.class);
    passwordCredentialRepository = mock(PasswordCredentialRepository.class);
    totpFactorRepository = mock(TotpFactorRepository.class);
    passwordEncoder = mock(PasswordEncoder.class);
    when(passwordEncoder.encode(anyString())).thenReturn(DUMMY_PASSWORD_HASH);
    loginService =
        new LoginService(
            userRepository, passwordCredentialRepository, totpFactorRepository, passwordEncoder);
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

    assertEquals(USER_ID, authenticatedAccount.userId());
    assertEquals("student_1", authenticatedAccount.username());
    assertEquals(Set.of("STUDENT"), authenticatedAccount.roleCodes());
    verify(userRepository).findByCanonicalEmail("student@example.edu");
    verify(passwordEncoder).matches("correct-password", PASSWORD_HASH);
    verify(totpFactorRepository).findById(USER_ID);
  }

  @Test
  void requiresMfaAfterCorrectPasswordWhenFactorIsActive() {
    ApplicationUserEntity user = mock(ApplicationUserEntity.class);
    PasswordCredentialEntity credential = mock(PasswordCredentialEntity.class);
    TotpFactorEntity activeFactor = pendingFactor();
    activeFactor.activate(Instant.now());
    when(user.getId()).thenReturn(USER_ID);
    when(credential.getPasswordHash()).thenReturn(PASSWORD_HASH);
    when(userRepository.findByCanonicalEmail("student@example.edu")).thenReturn(Optional.of(user));
    when(passwordCredentialRepository.findByUserId(USER_ID)).thenReturn(Optional.of(credential));
    when(passwordEncoder.matches("correct-password", PASSWORD_HASH)).thenReturn(true);
    when(totpFactorRepository.findById(USER_ID)).thenReturn(Optional.of(activeFactor));

    MfaChallengeRequiredException exception =
        assertThrows(
            MfaChallengeRequiredException.class,
            () -> loginService.login("student@example.edu", "correct-password"));

    assertEquals(USER_ID, exception.getUserId());
    verify(totpFactorRepository).findById(USER_ID);
  }

  @Test
  void requiresEnrollmentForAdminAfterCorrectPasswordWhenNoFactorExists() {
    ApplicationUserEntity user = mock(ApplicationUserEntity.class);
    PasswordCredentialEntity credential = mock(PasswordCredentialEntity.class);
    when(user.getId()).thenReturn(USER_ID);
    when(user.getRoles()).thenReturn(Set.of(new RoleEntity("ADMIN")));
    when(credential.getPasswordHash()).thenReturn(PASSWORD_HASH);
    when(userRepository.findByCanonicalEmail("admin@example.edu")).thenReturn(Optional.of(user));
    when(passwordCredentialRepository.findByUserId(USER_ID)).thenReturn(Optional.of(credential));
    when(passwordEncoder.matches("correct-password", PASSWORD_HASH)).thenReturn(true);
    when(totpFactorRepository.findById(USER_ID)).thenReturn(Optional.empty());

    MfaEnrollmentRequiredException exception =
        assertThrows(
            MfaEnrollmentRequiredException.class,
            () -> loginService.login("admin@example.edu", "correct-password"));

    assertEquals(USER_ID, exception.getUserId());
    verify(totpFactorRepository).findById(USER_ID);
  }

  @Test
  void allowsNormalLoginWhenFactorIsOnlyPending() {
    ApplicationUserEntity user = mock(ApplicationUserEntity.class);
    PasswordCredentialEntity credential = mock(PasswordCredentialEntity.class);
    when(user.getId()).thenReturn(USER_ID);
    when(user.getUsername()).thenReturn("student_1");
    when(user.getRoles()).thenReturn(Set.of(new RoleEntity("STUDENT")));
    when(credential.getPasswordHash()).thenReturn(PASSWORD_HASH);
    when(userRepository.findByCanonicalEmail("student@example.edu")).thenReturn(Optional.of(user));
    when(passwordCredentialRepository.findByUserId(USER_ID)).thenReturn(Optional.of(credential));
    when(passwordEncoder.matches("correct-password", PASSWORD_HASH)).thenReturn(true);
    when(totpFactorRepository.findById(USER_ID)).thenReturn(Optional.of(pendingFactor()));

    AuthenticatedAccount account = loginService.login("student@example.edu", "correct-password");

    assertEquals(USER_ID, account.userId());
    verify(totpFactorRepository).findById(USER_ID);
  }

  @Test
  void verifiedGoogleIdentityUsesTheSameAdminAndActiveFactorPolicyWithoutPasswordLookup() {
    var admin = mock(ApplicationUserEntity.class);
    when(admin.getId()).thenReturn(USER_ID);
    when(admin.getRoles()).thenReturn(Set.of(new RoleEntity("ADMIN")));
    when(userRepository.findById(USER_ID)).thenReturn(Optional.of(admin));

    assertThrows(
        MfaEnrollmentRequiredException.class,
        () -> loginService.loginVerifiedGoogleAccount(USER_ID));

    TotpFactorEntity active = pendingFactor();
    active.activate(Instant.now());
    when(totpFactorRepository.findById(USER_ID)).thenReturn(Optional.of(active));

    assertThrows(
        MfaChallengeRequiredException.class,
        () -> loginService.loginVerifiedGoogleAccount(USER_ID));
    verifyNoInteractions(passwordCredentialRepository);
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
    verify(totpFactorRepository, never()).findById(USER_ID);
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
    verify(totpFactorRepository, never()).findById(USER_ID);
  }

  private TotpFactorEntity pendingFactor() {
    return new TotpFactorEntity(
        mock(ApplicationUserEntity.class), new byte[] {1, 2, 3}, Instant.now().plusSeconds(60));
  }
}
