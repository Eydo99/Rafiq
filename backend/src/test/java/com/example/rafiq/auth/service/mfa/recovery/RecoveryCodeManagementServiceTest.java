package com.example.rafiq.auth.service.mfa.recovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.entity.PasswordCredentialEntity;
import com.example.rafiq.auth.persistence.repository.PasswordCredentialRepository;
import com.example.rafiq.auth.service.account.InvalidCredentialException;
import com.example.rafiq.auth.service.mfa.challenge.MfaLoginService;
import com.example.rafiq.auth.service.mfa.totp.InvalidTotpCodeException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.security.crypto.password.PasswordEncoder;

class RecoveryCodeManagementServiceTest {

  private static final UUID USER_ID = UUID.fromString("ae8041d3-e7e8-49be-9dd4-12f5b6cc965d");
  private static final String CURRENT_PASSWORD = "correct-current-password";
  private static final String PASSWORD_HASH = "stored-password-hash";
  private static final String MFA_CODE = "123456";

  private PasswordCredentialRepository passwordCredentialRepository;
  private PasswordEncoder passwordEncoder;
  private MfaLoginService mfaLoginService;
  private RecoveryCodeService recoveryCodeService;
  private RecoveryCodeManagementService managementService;
  private PasswordCredentialEntity credential;

  @BeforeEach
  void setUp() {
    passwordCredentialRepository = mock(PasswordCredentialRepository.class);
    passwordEncoder = mock(PasswordEncoder.class);
    mfaLoginService = mock(MfaLoginService.class);
    recoveryCodeService = mock(RecoveryCodeService.class);
    managementService =
        new RecoveryCodeManagementService(
            passwordCredentialRepository, passwordEncoder, mfaLoginService, recoveryCodeService);

    credential = mock(PasswordCredentialEntity.class);
    when(passwordCredentialRepository.findByUserId(USER_ID)).thenReturn(Optional.of(credential));
    when(credential.getPasswordHash()).thenReturn(PASSWORD_HASH);
  }

  @Test
  void rejectsWrongPasswordBeforeVerifyingMfaOrReplacingCodes() {
    when(passwordEncoder.matches(CURRENT_PASSWORD, PASSWORD_HASH)).thenReturn(false);

    assertThrows(
        InvalidCredentialException.class,
        () -> managementService.regenerate(USER_ID, CURRENT_PASSWORD, MFA_CODE));

    verifyNoInteractions(mfaLoginService, recoveryCodeService);
  }

  @Test
  void verifiesMfaBeforeReplacingAndReturningRecoveryCodes() {
    List<String> expectedCodes =
        List.of(
            "code-01", "code-02", "code-03", "code-04", "code-05", "code-06", "code-07", "code-08",
            "code-09", "code-10");
    when(passwordEncoder.matches(CURRENT_PASSWORD, PASSWORD_HASH)).thenReturn(true);
    when(recoveryCodeService.generateNewSet(USER_ID)).thenReturn(expectedCodes);

    List<String> actualCodes = managementService.regenerate(USER_ID, CURRENT_PASSWORD, MFA_CODE);

    assertEquals(expectedCodes, actualCodes);
    InOrder calls = inOrder(mfaLoginService, recoveryCodeService);
    calls.verify(mfaLoginService).verify(USER_ID, MFA_CODE);
    calls.verify(recoveryCodeService).generateNewSet(USER_ID);
  }

  @Test
  void doesNotReplaceCodesWhenMfaVerificationFails() {
    when(passwordEncoder.matches(CURRENT_PASSWORD, PASSWORD_HASH)).thenReturn(true);
    doThrow(new InvalidTotpCodeException("invalid MFA code"))
        .when(mfaLoginService)
        .verify(USER_ID, MFA_CODE);

    assertThrows(
        InvalidTotpCodeException.class,
        () -> managementService.regenerate(USER_ID, CURRENT_PASSWORD, MFA_CODE));

    verify(recoveryCodeService, never()).generateNewSet(USER_ID);
  }

  @Test
  void rejectsUserWithoutPasswordCredentialBeforeVerifyingMfa() {
    when(passwordCredentialRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

    assertThrows(
        InvalidCredentialException.class,
        () -> managementService.regenerate(USER_ID, CURRENT_PASSWORD, MFA_CODE));

    verifyNoInteractions(passwordEncoder, mfaLoginService, recoveryCodeService);
  }
}
