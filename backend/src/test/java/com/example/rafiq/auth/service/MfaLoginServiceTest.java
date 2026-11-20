package com.example.rafiq.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.RoleEntity;
import com.example.rafiq.auth.persistence.TotpFactorEntity;
import com.example.rafiq.auth.persistence.TotpFactorRepository;
import com.example.rafiq.auth.persistence.TotpFactorStatus;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MfaLoginServiceTest {

  private static final UUID USER_ID = UUID.fromString("b84f44b5-3599-499e-a074-854863cd1d08");
  private static final String SECRET = "JBSWY3DPEHPK3PXP";
  private static final byte[] CIPHERTEXT = new byte[] {7, 6, 5, 4};
  private static final long MATCHING_STEP = 1_000_000L;

  private ApplicationUserRepository userRepository;
  private TotpFactorRepository factorRepository;
  private TotpSecretProtector secretProtector;
  private TotpCodeService totpCodeService;
  private MfaLoginService mfaLoginService;

  @BeforeEach
  void setUp() {
    userRepository = mock(ApplicationUserRepository.class);
    factorRepository = mock(TotpFactorRepository.class);
    secretProtector = mock(TotpSecretProtector.class);
    totpCodeService = mock(TotpCodeService.class);
    mfaLoginService =
        new MfaLoginService(userRepository, factorRepository, secretProtector, totpCodeService);
  }

  @Test
  void verifiesCodeConsumesItsStepAndReturnsAccount() {
    TotpFactorEntity factor = activeFactor();
    ApplicationUserEntity user = mock(ApplicationUserEntity.class);
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(factor));
    when(secretProtector.decrypt(any(byte[].class))).thenReturn(SECRET);
    when(totpCodeService.findMatchingTimeStep(SECRET, "123456"))
        .thenReturn(OptionalLong.of(MATCHING_STEP));
    when(factorRepository.markStepUsedIfNewer(USER_ID, MATCHING_STEP, TotpFactorStatus.ACTIVE))
        .thenReturn(1);
    when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
    when(user.getId()).thenReturn(USER_ID);
    when(user.getUsername()).thenReturn("student_1");
    when(user.getRoles()).thenReturn(Set.of(new RoleEntity("STUDENT")));

    AuthenticatedAccount account = mfaLoginService.verify(USER_ID, "123456");

    assertEquals(USER_ID, account.userId());
    assertEquals("student_1", account.username());
    assertEquals(Set.of("STUDENT"), account.roleCodes());
    verify(secretProtector).decrypt(CIPHERTEXT);
    verify(factorRepository).markStepUsedIfNewer(USER_ID, MATCHING_STEP, TotpFactorStatus.ACTIVE);
  }

  @Test
  void rejectsCodeThatDoesNotMatchAnyAllowedStep() {
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(activeFactor()));
    when(secretProtector.decrypt(any(byte[].class))).thenReturn(SECRET);
    when(totpCodeService.findMatchingTimeStep(SECRET, "000000")).thenReturn(OptionalLong.empty());

    assertThrows(InvalidTotpCodeException.class, () -> mfaLoginService.verify(USER_ID, "000000"));

    verify(factorRepository, never()).markStepUsedIfNewer(any(), anyLong(), any());
    verify(userRepository, never()).findById(USER_ID);
  }

  @Test
  void rejectsPreviouslyUsedTimeStep() {
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.of(activeFactor()));
    when(secretProtector.decrypt(any(byte[].class))).thenReturn(SECRET);
    when(totpCodeService.findMatchingTimeStep(SECRET, "123456"))
        .thenReturn(OptionalLong.of(MATCHING_STEP));
    when(factorRepository.markStepUsedIfNewer(USER_ID, MATCHING_STEP, TotpFactorStatus.ACTIVE))
        .thenReturn(0);

    assertThrows(InvalidTotpCodeException.class, () -> mfaLoginService.verify(USER_ID, "123456"));

    verify(userRepository, never()).findById(USER_ID);
  }

  @Test
  void rejectsMissingOrInactiveFactorWithoutDecryptingSecret() {
    when(factorRepository.findById(USER_ID)).thenReturn(Optional.empty());

    assertThrows(InvalidTotpCodeException.class, () -> mfaLoginService.verify(USER_ID, "123456"));

    verify(secretProtector, never()).decrypt(any(byte[].class));
    verify(totpCodeService, never()).findMatchingTimeStep(anyString(), anyString());
    verify(factorRepository, never()).markStepUsedIfNewer(any(), anyLong(), any());
  }

  private TotpFactorEntity activeFactor() {
    Instant now = Instant.now();
    TotpFactorEntity factor =
        new TotpFactorEntity(mock(ApplicationUserEntity.class), CIPHERTEXT, now.plusSeconds(600));
    factor.activate(now);
    return factor;
  }
}
