package com.example.rafiq.auth.service.mfa.enrollment;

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

import com.example.rafiq.auth.api.response.EnrollmentSetup;
import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.entity.PasswordCredentialEntity;
import com.example.rafiq.auth.persistence.entity.TotpFactorEntity;
import com.example.rafiq.auth.persistence.model.TotpFactorStatus;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.PasswordCredentialRepository;
import com.example.rafiq.auth.persistence.repository.TotpFactorRepository;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.account.InvalidCredentialException;
import com.example.rafiq.auth.service.mfa.challenge.MfaLoginService;
import com.example.rafiq.auth.service.mfa.recovery.RecoveryCodeService;
import com.example.rafiq.auth.service.mfa.totp.InvalidTotpCodeException;
import com.example.rafiq.auth.service.mfa.totp.TotpCodeService;
import com.example.rafiq.auth.service.mfa.totp.TotpSecretProtector;
import java.time.Instant;
import java.util.List;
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
  private RecoveryCodeService recoveryCodeService;
  private MfaLoginService mfaLoginService;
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
    recoveryCodeService = mock(RecoveryCodeService.class);
    mfaLoginService = mock(MfaLoginService.class);

    enrollmentService =
        new TotpEnrollmentService(
            userRepository,
            passwordRepository,
            factorRepository,
            passwordEncoder,
            totpCodeService,
            secretProtector,
            recoveryCodeService,
            mfaLoginService);

    user = mock(ApplicationUserEntity.class);
    when(user.getId()).thenReturn(USER_ID);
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
    List<String> expectedRecoveryCodes =
        List.of(
            "recovery-code-01",
            "recovery-code-02",
            "recovery-code-03",
            "recovery-code-04",
            "recovery-code-05",
            "recovery-code-06",
            "recovery-code-07",
            "recovery-code-08",
            "recovery-code-09",
            "recovery-code-10");
    TotpFactorEntity pendingFactor = factorExpiringAt(Instant.now().plusSeconds(60));
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(pendingFactor));
    when(secretProtector.decrypt(any(byte[].class))).thenReturn(SECRET);
    when(totpCodeService.isValidCode(SECRET, "123456")).thenReturn(true);
    when(recoveryCodeService.generateNewSet(USER_ID)).thenReturn(expectedRecoveryCodes);

    List<String> recoveryCodes = enrollmentService.confirmEnrollment(USER_ID, "123456");

    assertEquals(expectedRecoveryCodes, recoveryCodes);
    assertEquals(TotpFactorStatus.ACTIVE, pendingFactor.getStatus());
    assertNull(pendingFactor.getPendingExpiresAt());
    var ciphertextCaptor = org.mockito.ArgumentCaptor.forClass(byte[].class);
    verify(secretProtector).decrypt(ciphertextCaptor.capture());
    assertTrue(java.util.Arrays.equals(CIPHERTEXT, ciphertextCaptor.getValue()));
    verify(totpCodeService).isValidCode(SECRET, "123456");
    verify(recoveryCodeService).generateNewSet(USER_ID);
  }

  @Test
  void confirmsAdminEnrollmentAndConsumesCodeBeforeReturningAuthenticatedAccount() {
    List<String> recoveryCodes = List.of("recovery-code-01", "recovery-code-02");
    TotpFactorEntity pendingFactor = factorExpiringAt(Instant.now().plusSeconds(60));
    AuthenticatedAccount expectedAccount =
        new AuthenticatedAccount(USER_ID, "admin_1", java.util.Set.of("ADMIN"));
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(pendingFactor));
    when(secretProtector.decrypt(any(byte[].class))).thenReturn(SECRET);
    when(totpCodeService.isValidCode(SECRET, "123456")).thenReturn(true);
    when(recoveryCodeService.generateNewSet(USER_ID)).thenReturn(recoveryCodes);
    when(mfaLoginService.verify(USER_ID, "123456")).thenReturn(expectedAccount);

    MfaEnrollmentConfirmation result =
        enrollmentService.confirmEnrollmentAndAuthenticate(USER_ID, "123456");

    assertEquals(expectedAccount, result.account());
    assertEquals(recoveryCodes, result.recoveryCodes());
    assertEquals(TotpFactorStatus.ACTIVE, pendingFactor.getStatus());
    verify(mfaLoginService).verify(USER_ID, "123456");
  }

  @Test
  void rejectsConfirmationWhenNoPendingEnrollmentExists() {
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.empty());

    assertThrows(
        TotpEnrollmentNotFoundException.class,
        () -> enrollmentService.confirmEnrollment(USER_ID, "123456"));

    verifyNoInteractions(secretProtector, totpCodeService, recoveryCodeService);
  }

  @Test
  void rejectsExpiredPendingEnrollmentBeforeDecryptingSecret() {
    TotpFactorEntity expiredFactor = factorExpiringAt(Instant.now().minusSeconds(1));
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(expiredFactor));

    assertThrows(
        TotpEnrollmentExpiredException.class,
        () -> enrollmentService.confirmEnrollment(USER_ID, "123456"));

    verifyNoInteractions(secretProtector, totpCodeService, recoveryCodeService);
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
    verifyNoInteractions(recoveryCodeService);
  }

  @Test
  void startsReplacementAfterPasswordAndExistingMfaAreVerified() {
    TotpFactorEntity activeFactor = activeFactor();
    when(factorRepository.findById(USER_ID))
        .thenReturn(Optional.of(activeFactor), Optional.of(activeFactor));
    when(mfaLoginService.verify(USER_ID, "123456"))
        .thenReturn(new AuthenticatedAccount(USER_ID, "student_1", java.util.Set.of("STUDENT")));
    when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
    when(totpCodeService.generateSecret()).thenReturn("NEW-TOTP-SECRET");
    byte[] replacementCiphertext = new byte[] {5, 6, 7, 8};
    when(secretProtector.encrypt("NEW-TOTP-SECRET")).thenReturn(replacementCiphertext);
    when(totpCodeService.createProvisioningUri("student@example.edu", "NEW-TOTP-SECRET"))
        .thenReturn("otpauth://totp/Rafiq?secret=NEW-TOTP-SECRET");

    EnrollmentSetup setup = enrollmentService.startReplacement(USER_ID, CURRENT_PASSWORD, "123456");

    assertEquals("otpauth://totp/Rafiq?secret=NEW-TOTP-SECRET", setup.provisioningUri());
    assertTrue(setup.expirationTime().isAfter(Instant.now()));
    assertTrue(java.util.Arrays.equals(CIPHERTEXT, activeFactor.getEncryptedSecretCypherText()));
    assertTrue(
        java.util.Arrays.equals(
            replacementCiphertext, activeFactor.getReplacementSecretCipherText()));
    assertTrue(activeFactor.getReplacementExpiresAt().isAfter(Instant.now()));
    verify(mfaLoginService).verify(USER_ID, "123456");
  }

  @Test
  void rejectsReplacementWhenCurrentPasswordIsWrong() {
    when(passwordEncoder.matches(CURRENT_PASSWORD, PASSWORD_HASH)).thenReturn(false);

    assertThrows(
        InvalidCredentialException.class,
        () -> enrollmentService.startReplacement(USER_ID, CURRENT_PASSWORD, "123456"));

    verifyNoInteractions(factorRepository, mfaLoginService, totpCodeService, secretProtector);
  }

  @Test
  void rejectsReplacementWhenExistingMfaProofFails() {
    TotpFactorEntity activeFactor = activeFactor();
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(activeFactor));
    when(mfaLoginService.verify(USER_ID, "000000"))
        .thenThrow(new InvalidTotpCodeException("invalid"));

    assertThrows(
        InvalidTotpCodeException.class,
        () -> enrollmentService.startReplacement(USER_ID, CURRENT_PASSWORD, "000000"));

    assertTrue(java.util.Arrays.equals(CIPHERTEXT, activeFactor.getEncryptedSecretCypherText()));
    assertNull(activeFactor.getReplacementExpiresAt());
    verifyNoInteractions(totpCodeService, secretProtector, recoveryCodeService);
  }

  @Test
  void rejectsStartingSecondReplacementWhileOneIsPending() {
    TotpFactorEntity activeFactor = activeFactor();
    activeFactor.beginReplacement(
        new byte[] {5, 6, 7, 8}, Instant.now().plusSeconds(60), Instant.now());
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(activeFactor));

    assertThrows(
        TotpEnrollmentAlreadyPendingException.class,
        () -> enrollmentService.startReplacement(USER_ID, CURRENT_PASSWORD, "123456"));

    verifyNoInteractions(mfaLoginService, totpCodeService, secretProtector);
  }

  @Test
  void confirmsReplacementAndIssuesNewRecoveryCodes() {
    TotpFactorEntity activeFactor = activeFactor();
    byte[] replacementCiphertext = new byte[] {5, 6, 7, 8};
    activeFactor.beginReplacement(
        replacementCiphertext, Instant.now().plusSeconds(60), Instant.now());
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(activeFactor));
    when(secretProtector.decrypt(replacementCiphertext)).thenReturn("NEW-TOTP-SECRET");
    when(totpCodeService.findMatchingTimeStep("NEW-TOTP-SECRET", "654321"))
        .thenReturn(java.util.OptionalLong.of(12345));
    List<String> expectedRecoveryCodes = List.of("new-code-01", "new-code-02");
    when(recoveryCodeService.generateNewSet(USER_ID)).thenReturn(expectedRecoveryCodes);

    List<String> recoveryCodes = enrollmentService.confirmReplacement(USER_ID, "654321");

    assertEquals(expectedRecoveryCodes, recoveryCodes);
    assertTrue(
        java.util.Arrays.equals(
            replacementCiphertext, activeFactor.getEncryptedSecretCypherText()));
    assertNull(activeFactor.getReplacementExpiresAt());
    verify(totpCodeService).findMatchingTimeStep("NEW-TOTP-SECRET", "654321");
    verify(recoveryCodeService).generateNewSet(USER_ID);
  }

  @Test
  void rejectsInvalidReplacementCodeAndKeepsOldSecretAndRecoveryCodes() {
    TotpFactorEntity activeFactor = activeFactor();
    byte[] replacementCiphertext = new byte[] {5, 6, 7, 8};
    activeFactor.beginReplacement(
        replacementCiphertext, Instant.now().plusSeconds(60), Instant.now());
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(activeFactor));
    when(secretProtector.decrypt(replacementCiphertext)).thenReturn("NEW-TOTP-SECRET");
    when(totpCodeService.findMatchingTimeStep("NEW-TOTP-SECRET", "000000"))
        .thenReturn(java.util.OptionalLong.empty());

    assertThrows(
        InvalidTotpCodeException.class,
        () -> enrollmentService.confirmReplacement(USER_ID, "000000"));

    assertTrue(java.util.Arrays.equals(CIPHERTEXT, activeFactor.getEncryptedSecretCypherText()));
    assertTrue(
        java.util.Arrays.equals(
            replacementCiphertext, activeFactor.getReplacementSecretCipherText()));
    verifyNoInteractions(recoveryCodeService);
  }

  @Test
  void rejectsConfirmationWhenNoReplacementIsPending() {
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(activeFactor()));

    assertThrows(
        TotpReplacementNotPendingException.class,
        () -> enrollmentService.confirmReplacement(USER_ID, "123456"));

    verifyNoInteractions(secretProtector, totpCodeService, recoveryCodeService);
  }

  @Test
  void rejectsExpiredReplacementBeforeDecryptingSecret() {
    TotpFactorEntity activeFactor = mock(TotpFactorEntity.class);
    when(activeFactor.getStatus()).thenReturn(TotpFactorStatus.ACTIVE);
    when(activeFactor.getReplacementExpiresAt()).thenReturn(Instant.now().minusSeconds(1));
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(activeFactor));

    assertThrows(
        TotpEnrollmentExpiredException.class,
        () -> enrollmentService.confirmReplacement(USER_ID, "123456"));

    verifyNoInteractions(secretProtector, totpCodeService, recoveryCodeService);
  }

  private TotpFactorEntity factorExpiringAt(Instant expiresAt) {
    return new TotpFactorEntity(mock(ApplicationUserEntity.class), CIPHERTEXT, expiresAt);
  }

  private TotpFactorEntity activeFactor() {
    TotpFactorEntity factor = factorExpiringAt(Instant.now().plusSeconds(60));
    factor.activate(Instant.now());
    return factor;
  }
}
