package com.example.rafiq.auth.persistence;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.rafiq.auth.persistence.entity.PendingSignupEntity;
import com.example.rafiq.auth.persistence.entity.SignupOtpSendEntity;
import com.example.rafiq.auth.persistence.repository.PendingSignupRepository;
import com.example.rafiq.auth.persistence.repository.SignupOtpSendRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PendingSignupPersistenceTest {

  @Autowired private JdbcTemplate jdbc;
  @Autowired private PendingSignupRepository pendingSignups;
  @Autowired private SignupOtpSendRepository otpSends;
  @Autowired private EntityManager entityManager;

  @Test
  void findsSavedPendingSignupByCanonicalEmail() {
    Instant now = Instant.parse("2026-12-02T10:00:00Z");
    UUID signupId = UUID.randomUUID();
    byte[] verifier = {1, 2, 3};
    pendingSignups.saveAndFlush(
        new PendingSignupEntity(
            signupId,
            "Pending-Repo@example.test",
            "pending-repo@example.test",
            "pending_repo",
            "test-password-hash",
            verifier,
            now.plusSeconds(600),
            now));
    entityManager.clear();

    PendingSignupEntity loaded =
        pendingSignups.findByCanonicalEmail("pending-repo@example.test").orElseThrow();

    assertEquals(signupId, loaded.getId());
    assertEquals("Pending-Repo@example.test", loaded.getOriginalEmail());
    assertArrayEquals(verifier, loaded.getOtpVerifier());
  }

  @Test
  void findsLatestSendForTheRequestedEmailIncludingInitialSends() {
    Instant now = Instant.parse("2026-12-02T10:00:00Z");
    String email = "latest-send@example.test";
    otpSends.saveAllAndFlush(
        List.of(
            new SignupOtpSendEntity(email, now.minusSeconds(60), true),
            new SignupOtpSendEntity("other-send@example.test", now.plusSeconds(60), true),
            new SignupOtpSendEntity(email, now, false)));
    entityManager.clear();

    SignupOtpSendEntity latest =
        otpSends.findFirstByCanonicalEmailOrderBySentAtDesc(email).orElseThrow();

    assertEquals(now, latest.getSentAt());
    assertFalse(latest.isResend());
  }

  @Test
  void countsOnlyResendsForTheRequestedEmailAfterTheCutoff() {
    Instant cutoff = Instant.parse("2026-12-02T09:00:00Z");
    String email = "count-resends@example.test";
    otpSends.saveAllAndFlush(
        List.of(
            new SignupOtpSendEntity(email, cutoff.minusSeconds(1), true),
            new SignupOtpSendEntity(email, cutoff, true),
            new SignupOtpSendEntity(email, cutoff.plusSeconds(1), false),
            new SignupOtpSendEntity("other-count@example.test", cutoff.plusSeconds(2), true),
            new SignupOtpSendEntity(email, cutoff.plusSeconds(3), true),
            new SignupOtpSendEntity(email, cutoff.plusSeconds(4), true)));

    assertEquals(2L, otpSends.countByCanonicalEmailAndResendTrueAndSentAtAfter(email, cutoff));
  }

  @Test
  void storesPendingSignupWithZeroAttemptsAndNoAccount() {
    String email = "pending-student@example.test";

    insertPendingSignup(email, "pending_student");

    assertEquals(
        0,
        jdbc.queryForObject(
            "SELECT failed_attempts FROM pending_signup WHERE canonical_email = ?",
            Integer.class,
            email));
    assertEquals(
        0,
        jdbc.queryForObject(
            "SELECT count(*) FROM app_user WHERE canonical_email = ?", Integer.class, email));
  }

  @Test
  void rejectsDuplicatePendingCanonicalEmail() {
    String email = "pending-duplicate@example.test";
    insertPendingSignup(email, "pending_first");

    assertThrows(DuplicateKeyException.class, () -> insertPendingSignup(email, "pending_second"));
  }

  @Test
  void preservesOtpSendHistoryAfterPendingSignupIsDeleted() {
    String email = "pending-resend@example.test";
    insertPendingSignup(email, "pending_resend");
    jdbc.update(
        "INSERT INTO signup_otp_send (canonical_email, is_resend) VALUES (?, ?)", email, false);
    jdbc.update(
        "INSERT INTO signup_otp_send (canonical_email, is_resend) VALUES (?, ?)", email, true);

    assertEquals(1, jdbc.update("DELETE FROM pending_signup WHERE canonical_email = ?", email));

    assertEquals(
        2,
        jdbc.queryForObject(
            "SELECT count(*) FROM signup_otp_send WHERE canonical_email = ?",
            Integer.class,
            email));
    assertEquals(
        1,
        jdbc.queryForObject(
            "SELECT count(*) FROM signup_otp_send WHERE canonical_email = ? AND is_resend",
            Integer.class,
            email));
  }

  private void insertPendingSignup(String email, String username) {
    jdbc.update(
        """
        INSERT INTO pending_signup
          (original_email, canonical_email, username, password_hash, otp_verifier, otp_expires_at)
        VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP + INTERVAL '10 minutes')
        """,
        email,
        email,
        username,
        "test-password-hash",
        new byte[] {1, 2, 3});
  }
}
