package com.example.rafiq.auth.service.signup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.entity.PendingSignupEntity;
import com.example.rafiq.auth.persistence.entity.SignupOtpSendEntity;
import com.example.rafiq.auth.persistence.repository.PendingSignupRepository;
import com.example.rafiq.auth.persistence.repository.SignupOtpSendRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ResendSignupServiceTest {

  private static final String EMAIL = "student@gmail.com";
  private static final String ORIGINAL_EMAIL = "Student@gmail.com";
  private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");

  private final PendingSignupRepository pendingSignups = mock(PendingSignupRepository.class);
  private final SignupOtpSendRepository sends = mock(SignupOtpSendRepository.class);
  private final SignupOtpCodeService otpCodes = new SignupOtpCodeService(new byte[32]);
  private final ResendSignupService service =
      new ResendSignupService(pendingSignups, sends, otpCodes, Clock.fixed(NOW, ZoneOffset.UTC));
  private final UUID signupId = UUID.randomUUID();
  private final IssuedCode oldCode = otpCodes.issue(signupId);
  private final PendingSignupEntity pending =
      new PendingSignupEntity(
          signupId,
          ORIGINAL_EMAIL,
          EMAIL,
          "student",
          "hash",
          oldCode.verifier(),
          NOW,
          NOW.minusSeconds(600));

  @Test
  void blocksResendWithinSixtySecondsOfInitialSend() {
    givenPendingWithLastSend(NOW.minusSeconds(59));
    assertTrue(service.issueReplacement(EMAIL).isEmpty());
    verify(sends, never()).save(any());
    assertTrue(otpCodes.matches(signupId, oldCode.code(), pending.getOtpVerifier()));
  }

  @Test
  void replacesCodeAndResetsAttemptsAtCooldownBoundary() {
    givenPendingWithLastSend(NOW.minusSeconds(60));
    when(sends.countByCanonicalEmailAndResendTrueAndSentAtAfter(
            EMAIL, NOW.minus(Duration.ofHours(1))))
        .thenReturn(4L);
    for (int attempt = 0; attempt < 5; attempt++) {
      pending.recordFailedAttempt();
    }

    var replacement = service.issueReplacement(" Student@gmail.com ").orElseThrow();

    assertEquals(ORIGINAL_EMAIL, replacement.recipient());
    assertEquals(NOW.plus(Duration.ofMinutes(10)), pending.getOtpExpiresAt());
    assertEquals(0, pending.getFailedAttempts());
    assertFalse(otpCodes.matches(signupId, oldCode.code(), pending.getOtpVerifier()));
    assertTrue(otpCodes.matches(signupId, replacement.code(), pending.getOtpVerifier()));

    var send = ArgumentCaptor.forClass(SignupOtpSendEntity.class);
    verify(sends).save(send.capture());
    assertEquals(EMAIL, send.getValue().getCanonicalEmail());
    assertEquals(NOW, send.getValue().getSentAt());
    assertTrue(send.getValue().isResend());
  }

  @Test
  void blocksSixthResendInRollingHourEvenAfterCooldown() {
    givenPendingWithLastSend(NOW.minusSeconds(120));
    when(sends.countByCanonicalEmailAndResendTrueAndSentAtAfter(
            EMAIL, NOW.minus(Duration.ofHours(1))))
        .thenReturn(5L);

    assertTrue(service.issueReplacement(EMAIL).isEmpty());
    verify(sends, never()).save(any());
    assertTrue(otpCodes.matches(signupId, oldCode.code(), pending.getOtpVerifier()));
  }

  private void givenPendingWithLastSend(Instant lastSend) {
    when(pendingSignups.findForUpdateByCanonicalEmail(EMAIL)).thenReturn(Optional.of(pending));
    when(sends.findFirstByCanonicalEmailOrderBySentAtDesc(EMAIL))
        .thenReturn(Optional.of(new SignupOtpSendEntity(EMAIL, lastSend, false)));
  }
}
