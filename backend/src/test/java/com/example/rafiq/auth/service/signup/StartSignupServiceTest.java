package com.example.rafiq.auth.service.signup;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.entity.PendingSignupEntity;
import com.example.rafiq.auth.persistence.entity.SignupOtpSendEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.PendingSignupRepository;
import com.example.rafiq.auth.persistence.repository.SignupOtpSendRepository;
import com.example.rafiq.auth.service.account.UsernameAlreadyTakenException;
import com.example.rafiq.auth.service.google.GoogleSignupClaim;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

class StartSignupServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
  private static final String EMAIL = "student@gmail.com";
  private static final String USERNAME = "student_1";
  private static final String PASSWORD = "ExamplePassword1!";

  private final PendingSignupRepository repository = mock(PendingSignupRepository.class);
  private final SignupOtpSendRepository sends = mock(SignupOtpSendRepository.class);
  private final ApplicationUserRepository users = mock(ApplicationUserRepository.class);
  private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
  private final SignupOtpCodeService otpCodeService = spy(new SignupOtpCodeService(new byte[32]));
  private final StartSignupService service =
      new StartSignupService(
          repository,
          sends,
          users,
          otpCodeService,
          passwordEncoder,
          Clock.fixed(NOW, ZoneOffset.UTC));

  @Test
  void savesPendingSignupWithPasswordHashAndOtpBoundToItsId() {
    when(passwordEncoder.encode(PASSWORD)).thenReturn("encoded-password");

    IssuedCode issued =
        service
            .startNewSignup(" Student@gmail.com ", USERNAME, PASSWORD, Optional.empty())
            .orElseThrow();

    ArgumentCaptor<PendingSignupEntity> captor = ArgumentCaptor.forClass(PendingSignupEntity.class);
    verify(repository).save(captor.capture());
    PendingSignupEntity pending = captor.getValue();

    assertEquals("Student@gmail.com", pending.getOriginalEmail());
    assertEquals(EMAIL, pending.getCanonicalEmail());
    assertEquals(USERNAME, pending.getUsername());
    assertEquals("encoded-password", pending.getPasswordHash());
    assertEquals(NOW, pending.getCreatedAt());
    assertEquals(NOW.plus(Duration.ofMinutes(10)), pending.getOtpExpiresAt());
    assertEquals(0, pending.getFailedAttempts());
    assertArrayEquals(issued.verifier(), pending.getOtpVerifier());
    var send = ArgumentCaptor.forClass(SignupOtpSendEntity.class);
    verify(sends).save(send.capture());
    assertEquals(EMAIL, send.getValue().getCanonicalEmail());
    assertEquals(NOW, send.getValue().getSentAt());
    assertFalse(send.getValue().isResend());
    assertTrue(otpCodeService.matches(pending.getId(), issued.code(), pending.getOtpVerifier()));
  }

  @Test
  void attachesGoogleClaimOnlyToItsMatchingEmail() {
    when(passwordEncoder.encode(PASSWORD)).thenReturn("encoded-password");
    var claim = new GoogleSignupClaim("Student@gmail.com", "google-subject", NOW.plusSeconds(600));

    service.startNewSignup(EMAIL, USERNAME, PASSWORD, Optional.of(claim));
    service.startNewSignup("other@gmail.com", USERNAME, PASSWORD, Optional.of(claim));

    var rows = ArgumentCaptor.forClass(PendingSignupEntity.class);
    verify(repository, org.mockito.Mockito.times(2)).save(rows.capture());
    assertEquals("google-subject", rows.getAllValues().get(0).activeGoogleSubject(NOW));
    assertNull(rows.getAllValues().get(1).activeGoogleSubject(NOW));
  }

  @Test
  void skipsIssuanceWhenCanonicalEmailIsAlreadyRegistered() {
    when(users.existsByCanonicalEmail(EMAIL)).thenReturn(true);

    assertTrue(
        service
            .startNewSignup(" Student@gmail.com ", USERNAME, PASSWORD, Optional.empty())
            .isEmpty());

    verify(repository, never()).save(any());
    verifyNoInteractions(sends, otpCodeService, passwordEncoder);
    verify(users, never()).existsByUsername(any());
  }

  @Test
  void leavesAnExistingPendingSignupAndItsOtpUntouched() {
    when(repository.findByCanonicalEmail(EMAIL))
        .thenReturn(Optional.of(mock(PendingSignupEntity.class)));

    assertTrue(service.startNewSignup(EMAIL, USERNAME, PASSWORD, Optional.empty()).isEmpty());

    verify(repository, never()).save(any());
    verifyNoInteractions(otpCodeService, passwordEncoder);
    verify(users, never()).existsByUsername(any());
  }

  @Test
  void rejectsUsernameAlreadyUsedByAnAccount() {
    when(users.existsByUsername(USERNAME)).thenReturn(true);

    assertThrows(
        UsernameAlreadyTakenException.class,
        () -> service.startNewSignup(EMAIL, USERNAME, PASSWORD, Optional.empty()));

    verify(repository, never()).save(any());
    verifyNoInteractions(otpCodeService, passwordEncoder);
  }
}
