package com.example.rafiq.auth.service.mfa.totp;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.entity.PasswordCredentialEntity;
import com.example.rafiq.auth.persistence.entity.TotpFactorEntity;
import com.example.rafiq.auth.persistence.model.TotpFactorStatus;
import com.example.rafiq.auth.persistence.repository.PasswordCredentialRepository;
import com.example.rafiq.auth.persistence.repository.TotpFactorRepository;
import com.example.rafiq.auth.persistence.repository.TotpRecoveryCodeRepository;
import com.example.rafiq.auth.service.account.InvalidCredentialException;
import com.example.rafiq.auth.service.mfa.challenge.MfaLoginService;
import com.example.rafiq.auth.service.mfa.enrollment.TotpEnrollmentNotFoundException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class TotpManagementServiceTest {

  private static final UUID USER_ID = UUID.fromString("ae8041d3-e7e8-49be-9dd4-12f5b6cc965d");
  private static final String PASSWORD = "correct-current-password";
  private static final String HASH = "stored-password-hash";
  private static final String CODE = "123456";

  private TotpFactorRepository factorRepository;
  private TotpRecoveryCodeRepository recoveryCodeRepository;
  private PasswordCredentialRepository passwordRepository;
  private PasswordEncoder passwordEncoder;
  private MfaLoginService mfaLoginService;
  private TotpManagementService service;
  private PasswordCredentialEntity credential;
  private TotpFactorEntity factor;

  @BeforeEach
  void setUp() {
    factorRepository = mock(TotpFactorRepository.class);
    recoveryCodeRepository = mock(TotpRecoveryCodeRepository.class);
    passwordRepository = mock(PasswordCredentialRepository.class);
    passwordEncoder = mock(PasswordEncoder.class);
    mfaLoginService = mock(MfaLoginService.class);
    service =
        new TotpManagementService(
            factorRepository,
            recoveryCodeRepository,
            passwordRepository,
            passwordEncoder,
            mfaLoginService);

    credential = mock(PasswordCredentialEntity.class);
    factor = mock(TotpFactorEntity.class);
    when(passwordRepository.findByUserId(USER_ID)).thenReturn(Optional.of(credential));
    when(credential.getPasswordHash()).thenReturn(HASH);
  }

  @Test
  void reportsEnabledOnlyWhenFactorIsActive() {
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(factor));
    when(factor.getStatus()).thenReturn(TotpFactorStatus.ACTIVE);

    assertTrue(service.isEnabled(USER_ID));

    when(factor.getStatus()).thenReturn(TotpFactorStatus.PENDING);
    assertFalse(service.isEnabled(USER_ID));
  }

  @Test
  void reportsDisabledWhenFactorDoesNotExist() {
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.empty());

    assertFalse(service.isEnabled(USER_ID));
  }

  @Test
  void checksPasswordAndMfaBeforeDeletingFactorAndRecoveryCodes() {
    when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(factor));
    when(factor.getStatus()).thenReturn(TotpFactorStatus.ACTIVE);

    service.disable(USER_ID, PASSWORD, CODE);

    verify(mfaLoginService).verify(USER_ID, CODE);
    verify(recoveryCodeRepository).deleteAllForUser(USER_ID);
    verify(factorRepository).deleteById(USER_ID);
  }

  @Test
  void rejectsWrongPasswordWithoutCheckingMfaOrDeletingAnything() {
    when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(false);

    assertThrows(InvalidCredentialException.class, () -> service.disable(USER_ID, PASSWORD, CODE));

    verifyNoInteractions(mfaLoginService);
    verify(recoveryCodeRepository, never()).deleteAllForUser(USER_ID);
    verify(factorRepository, never()).deleteById(USER_ID);
  }

  @Test
  void rejectsDisableWhenFactorIsNotActive() {
    when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(factor));
    when(factor.getStatus()).thenReturn(TotpFactorStatus.PENDING);

    assertThrows(
        TotpEnrollmentNotFoundException.class, () -> service.disable(USER_ID, PASSWORD, CODE));

    verifyNoInteractions(mfaLoginService);
    verify(recoveryCodeRepository, never()).deleteAllForUser(USER_ID);
    verify(factorRepository, never()).deleteById(USER_ID);
  }

  @Test
  void doesNotDeleteFactorWhenMfaProofIsInvalid() {
    when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(factor));
    when(factor.getStatus()).thenReturn(TotpFactorStatus.ACTIVE);
    doThrow(new InvalidTotpCodeException("invalid code"))
        .when(mfaLoginService)
        .verify(USER_ID, CODE);

    assertThrows(InvalidTotpCodeException.class, () -> service.disable(USER_ID, PASSWORD, CODE));

    verify(recoveryCodeRepository, never()).deleteAllForUser(USER_ID);
    verify(factorRepository, never()).deleteById(USER_ID);
  }

  @Test
  void rejectsAccountWithoutPasswordCredential() {
    when(passwordRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

    assertThrows(InvalidCredentialException.class, () -> service.disable(USER_ID, PASSWORD, CODE));

    verifyNoInteractions(passwordEncoder, mfaLoginService);
    verify(recoveryCodeRepository, never()).deleteAllForUser(USER_ID);
    verify(factorRepository, never()).deleteById(USER_ID);
  }
}
