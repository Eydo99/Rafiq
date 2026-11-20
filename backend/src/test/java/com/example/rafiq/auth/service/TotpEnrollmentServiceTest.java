package com.example.rafiq.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.PasswordCredentialEntity;
import com.example.rafiq.auth.persistence.PasswordCredentialRepository;
import com.example.rafiq.auth.persistence.TotpFactorEntity;
import com.example.rafiq.auth.persistence.TotpFactorRepository;
import com.example.rafiq.auth.persistence.TotpFactorStatus;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class TotpEnrollmentServiceTest {

  private static final UUID USER_ID = UUID.fromString("e0a237e2-37b0-4c4c-8a10-462ee0850021");
  private static final String CURRENT_PASSWORD = "correct-current-password";
  private static final String PASSWORD_HASH = "stored-password-hash";
  private static final String SECRET = "TEST-ONLY-TOTP-SECRET";
  private static final byte[] CIPHERTEXT = new byte[] {1, 2, 3, 4};
  private static final String PROVISIONING_URI =
      "otpauth://totp/Rafiq:student@example.edu?secret=TEST-ONLY-TOTP-SECRET";

  private ApplicationUserRepository userRepository;
  private PasswordCredentialRepository passwordRepository;
  private TotpFactorRepository factorRepository;
  private PasswordEncoder passwordEncoder;
  private TotpCodeService totpCodeService;
  private TotpSecretProtector secretProtector;
  private TotpEnrollmentService enrollmentService;
  private ApplicationUserEntity user;
  private PasswordCredentialEntity credential;

  @BeforeEach
  void setUp() {
    userRepository = mock(ApplicationUserRepository.class);
    passwordRepository = mock(PasswordCredentialRepository.class);
    factorRepository = mock(TotpFactorRepository.class);
    passwordEncoder = mock(PasswordEncoder.class);
    totpCodeService = mock(TotpCodeService.class);
    secretProtector = mock(TotpSecretProtector.class);

    enrollmentService =
        new TotpEnrollmentService(
            userRepository,
            passwordRepository,
            factorRepository,
            passwordEncoder,
            totpCodeService,
            secretProtector);

    user = mock(ApplicationUserEntity.class);
    credential = mock(PasswordCredentialEntity.class);
    when(user.getCanonicalEmail()).thenReturn("student@example.edu");
    when(passwordRepository.findByUserId(USER_ID)).thenReturn(Optional.of(credential));
    when(credential.getPasswordHash()).thenReturn(PASSWORD_HASH);
    when(passwordEncoder.matches(CURRENT_PASSWORD, PASSWORD_HASH)).thenReturn(true);
  }

  @Test
  void startsEnrollmentAndPersistsOnlyEncryptedSecretAsPending() {
    when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.empty());
    when(totpCodeService.generateSecret()).thenReturn(SECRET);
    when(secretProtector.encrypt(SECRET)).thenReturn(CIPHERTEXT);
    when(totpCodeService.createProvisioningUri("student@example.edu", SECRET))
        .thenReturn(PROVISIONING_URI);

    Instant before = Instant.now();
    EnrollmentSetup setup = enrollmentService.startEnrollment(USER_ID, CURRENT_PASSWORD);
    Instant after = Instant.now();

    assertEquals(PROVISIONING_URI, setup.provisioningUri());
    assertNotNull(setup.expirationTime());
    assertTrue(setup.expirationTime().isAfter(before.plusSeconds(9 * 60)));
    assertTrue(setup.expirationTime().isBefore(after.plusSeconds(11 * 60)));

    var factorCaptor = org.mockito.ArgumentCaptor.forClass(TotpFactorEntity.class);
    verify(factorRepository).save(factorCaptor.capture());
    TotpFactorEntity savedFactor = factorCaptor.getValue();
    assertEquals(TotpFactorStatus.PENDING, savedFactor.getStatus());
    assertTrue(savedFactor.getPendingExpiresAt().isAfter(before));
    assertTrue(java.util.Arrays.equals(CIPHERTEXT, savedFactor.getEncryptedSecretCypherText()));
    assertFalse(
        java.util.Arrays.equals(
            SECRET.getBytes(java.nio.charset.StandardCharsets.UTF_8),
            savedFactor.getEncryptedSecretCypherText()));
  }

  @Test
  void rejectsWrongCurrentPasswordWithoutCreatingFactor() {
    when(passwordEncoder.matches(CURRENT_PASSWORD, PASSWORD_HASH)).thenReturn(false);

    assertThrows(
        InvalidCredentialException.class,
        () -> enrollmentService.startEnrollment(USER_ID, CURRENT_PASSWORD));

    verifyNoInteractions(userRepository, factorRepository, totpCodeService, secretProtector);
  }

  @Test
  void rejectsStartingEnrollmentWhenFactorIsAlreadyActive() {
    when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
    TotpFactorEntity activeFactor = factorExpiringAt(Instant.now().plusSeconds(60));
    activeFactor.activate(Instant.now());
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(activeFactor));

    assertThrows(
        TotpAlreadyEnabledException.class,
        () -> enrollmentService.startEnrollment(USER_ID, CURRENT_PASSWORD));

    verify(factorRepository, never()).save(any(TotpFactorEntity.class));
    verifyNoInteractions(totpCodeService, secretProtector);
  }

  @Test
  void rejectsStartingEnrollmentWhenPendingSetupHasNotExpired() {
    when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
    TotpFactorEntity pendingFactor = factorExpiringAt(Instant.now().plusSeconds(60));
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(pendingFactor));

    assertThrows(
        TotpEnrollmentAlreadyPendingException.class,
        () -> enrollmentService.startEnrollment(USER_ID, CURRENT_PASSWORD));

    verify(factorRepository, never()).save(any(TotpFactorEntity.class));
    verifyNoInteractions(totpCodeService, secretProtector);
  }

  @Test
  void replacesExpiredPendingSetup() {
    when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
    TotpFactorEntity expiredFactor = factorExpiringAt(Instant.now().minusSeconds(1));
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(expiredFactor));
    when(totpCodeService.generateSecret()).thenReturn(SECRET);
    when(secretProtector.encrypt(SECRET)).thenReturn(CIPHERTEXT);
    when(totpCodeService.createProvisioningUri("student@example.edu", SECRET))
        .thenReturn(PROVISIONING_URI);

    enrollmentService.startEnrollment(USER_ID, CURRENT_PASSWORD);

    verify(factorRepository).delete(expiredFactor);
    verify(factorRepository).flush();
    verify(factorRepository).save(any(TotpFactorEntity.class));
  }

  @Test
  void confirmsEnrollmentOnlyAfterValidCode() {
    TotpFactorEntity pendingFactor = factorExpiringAt(Instant.now().plusSeconds(60));
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(pendingFactor));
    when(secretProtector.decrypt(any(byte[].class))).thenReturn(SECRET);
    when(totpCodeService.isValidCode(SECRET, "123456")).thenReturn(true);

    enrollmentService.confirmEnrollment(USER_ID, "123456");

    assertEquals(TotpFactorStatus.ACTIVE, pendingFactor.getStatus());
    assertNull(pendingFactor.getPendingExpiresAt());
    var ciphertextCaptor = org.mockito.ArgumentCaptor.forClass(byte[].class);
    verify(secretProtector).decrypt(ciphertextCaptor.capture());
    assertTrue(java.util.Arrays.equals(CIPHERTEXT, ciphertextCaptor.getValue()));
    verify(totpCodeService).isValidCode(SECRET, "123456");
  }

  @Test
  void rejectsConfirmationWhenNoPendingEnrollmentExists() {
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.empty());

    assertThrows(
        TotpEnrollmentNotFoundException.class,
        () -> enrollmentService.confirmEnrollment(USER_ID, "123456"));

    verifyNoInteractions(secretProtector, totpCodeService);
  }

  @Test
  void rejectsExpiredPendingEnrollmentBeforeDecryptingSecret() {
    TotpFactorEntity expiredFactor = factorExpiringAt(Instant.now().minusSeconds(1));
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(expiredFactor));

    assertThrows(
        TotpEnrollmentExpiredException.class,
        () -> enrollmentService.confirmEnrollment(USER_ID, "123456"));

    verifyNoInteractions(secretProtector, totpCodeService);
  }

  @Test
  void rejectsInvalidCodeAndLeavesFactorPending() {
    TotpFactorEntity pendingFactor = factorExpiringAt(Instant.now().plusSeconds(60));
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(pendingFactor));
    when(secretProtector.decrypt(any(byte[].class))).thenReturn(SECRET);
    when(totpCodeService.isValidCode(SECRET, "000000")).thenReturn(false);

    assertThrows(
        InvalidTotpCodeException.class,
        () -> enrollmentService.confirmEnrollment(USER_ID, "000000"));

    assertEquals(TotpFactorStatus.PENDING, pendingFactor.getStatus());
  }

  private TotpFactorEntity factorExpiringAt(Instant expiresAt) {
    return new TotpFactorEntity(mock(ApplicationUserEntity.class), CIPHERTEXT, expiresAt);
  }
}
