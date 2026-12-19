package com.example.rafiq.auth.service.mfa.recovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.entity.TotpRecoveryCodeEntity;
import com.example.rafiq.auth.persistence.repository.TotpRecoveryCodeRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

class RecoveryCodeServiceTest {

  private static final UUID USER_ID = UUID.fromString("d8be8d41-22ca-4c5f-a2ca-72521745d941");

  private TotpRecoveryCodeRepository recoveryCodeRepository;
  private RecoveryCodeService recoveryCodeService;

  @BeforeEach
  void setUp() {
    recoveryCodeRepository = mock(TotpRecoveryCodeRepository.class);
    recoveryCodeService = new RecoveryCodeService(recoveryCodeRepository);
  }

  @Test
  void generatesTenUniqueCodesAndPersistsOnlyTheirHashesAfterDeletingOldSet() {
    List<String> recoveryCodes = recoveryCodeService.generateNewSet(USER_ID);

    assertEquals(10, recoveryCodes.size());
    assertEquals(10, recoveryCodes.stream().distinct().count());
    for (String code : recoveryCodes) {
      assertTrue(code.matches("[A-Za-z0-9_-]{22}"));
      assertEquals(16, Base64.getUrlDecoder().decode(code).length);
    }

    ArgumentCaptor<Iterable<TotpRecoveryCodeEntity>> savedEntitiesCaptor =
        ArgumentCaptor.forClass(Iterable.class);
    InOrder calls = inOrder(recoveryCodeRepository);
    calls.verify(recoveryCodeRepository).deleteAllForUser(USER_ID);
    calls.verify(recoveryCodeRepository).saveAll(savedEntitiesCaptor.capture());

    List<TotpRecoveryCodeEntity> savedEntities = new ArrayList<>();
    savedEntitiesCaptor.getValue().forEach(savedEntities::add);
    assertEquals(10, savedEntities.size());

    List<byte[]> expectedHashes = recoveryCodes.stream().map(this::sha256).toList();
    for (TotpRecoveryCodeEntity entity : savedEntities) {
      assertEquals(USER_ID, entity.getUserId());
      assertEquals(32, entity.getCodeHash().length);
      assertTrue(
          expectedHashes.stream()
              .anyMatch(expectedHash -> MessageDigest.isEqual(expectedHash, entity.getCodeHash())));
    }

    for (String code : recoveryCodes) {
      assertFalse(
          savedEntities.stream()
              .anyMatch(
                  entity ->
                      MessageDigest.isEqual(
                          code.getBytes(StandardCharsets.US_ASCII), entity.getCodeHash())));
    }
  }

  @Test
  void returnsAnUnmodifiableListOfRecoveryCodes() {
    List<String> recoveryCodes = recoveryCodeService.generateNewSet(USER_ID);

    assertThrows(UnsupportedOperationException.class, () -> recoveryCodes.add("another-code"));
  }

  @Test
  void consumesAValidUnusedRecoveryCode() {
    String code = "AQIDBAUGBwgJCgsMDQ4PEA";
    when(recoveryCodeRepository.markUsedIfUnused(
            eq(USER_ID), any(byte[].class), any(Instant.class)))
        .thenReturn(1);

    assertTrue(recoveryCodeService.verifyAndConsume(USER_ID, code));

    ArgumentCaptor<byte[]> codeHashCaptor = ArgumentCaptor.forClass(byte[].class);
    verify(recoveryCodeRepository)
        .markUsedIfUnused(eq(USER_ID), codeHashCaptor.capture(), any(Instant.class));
    assertTrue(MessageDigest.isEqual(sha256(code), codeHashCaptor.getValue()));
  }

  @Test
  void rejectsARecoveryCodeThatWasAlreadyUsed() {
    String code = "AQIDBAUGBwgJCgsMDQ4PEA";
    when(recoveryCodeRepository.markUsedIfUnused(
            eq(USER_ID), any(byte[].class), any(Instant.class)))
        .thenReturn(0);

    assertFalse(recoveryCodeService.verifyAndConsume(USER_ID, code));
  }

  @Test
  void rejectsMalformedRecoveryCodeWithoutQueryingRepository() {
    assertFalse(recoveryCodeService.verifyAndConsume(USER_ID, "123456"));
    assertFalse(recoveryCodeService.verifyAndConsume(USER_ID, "not-a-recovery-code"));
    assertFalse(recoveryCodeService.verifyAndConsume(USER_ID, null));

    verify(recoveryCodeRepository, never())
        .markUsedIfUnused(any(UUID.class), any(byte[].class), any(Instant.class));
  }

  private byte[] sha256(String code) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.US_ASCII));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is unavailable", exception);
    }
  }
}
