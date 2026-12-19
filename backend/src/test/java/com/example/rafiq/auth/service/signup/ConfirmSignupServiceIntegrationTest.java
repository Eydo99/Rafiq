package com.example.rafiq.auth.service.signup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.rafiq.auth.config.PasswordEncodingConfig;
import com.example.rafiq.auth.config.SignupOtpConfig;
import com.example.rafiq.auth.persistence.entity.AccountProviderIdentityEntity;
import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.entity.PendingSignupEntity;
import com.example.rafiq.auth.persistence.repository.AccountProviderIdentityRepository;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.PasswordCredentialRepository;
import com.example.rafiq.auth.persistence.repository.PendingSignupRepository;
import com.example.rafiq.auth.service.account.SignupAccountWriter;
import com.example.rafiq.auth.service.google.GoogleIdentityAlreadyLinkedException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({SignupOtpConfig.class, SignupAccountWriter.class, PasswordEncodingConfig.class})
@TestPropertySource(properties = "SIGNUP_OTP_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ConfirmSignupServiceIntegrationTest {

  private static final String PASSWORD_HASH = "{bcrypt}test-fixture-hash";

  @Autowired private ConfirmSignupService confirmation;
  @Autowired private SignupOtpCodeService otpCodes;
  @Autowired private PendingSignupRepository pendingSignups;
  @Autowired private ApplicationUserRepository users;
  @Autowired private AccountProviderIdentityRepository identities;
  @Autowired private PasswordCredentialRepository credentials;
  @Autowired private JdbcTemplate jdbc;

  private final String username = "confirm_" + UUID.randomUUID().toString().substring(0, 12);
  private final String email = username + "@gmail.com";

  @AfterEach
  void removeTestRows() {
    jdbc.update("DELETE FROM pending_signup WHERE canonical_email = ?", email);
    jdbc.update("DELETE FROM app_user WHERE canonical_email = ?", email);
  }

  @Test
  void validCodeCreatesStudentWithExistingHashAndCannotBeReplayed() {
    IssuedCode issued = savePendingSignup(Instant.now().plus(10, ChronoUnit.MINUTES));

    assertTrue(confirmation.confirm(" " + email.toUpperCase(Locale.ROOT) + " ", issued.code()));

    ApplicationUserEntity user = users.findByCanonicalEmail(email).orElseThrow();
    assertEquals(username, user.getUsername());
    assertEquals(
        PASSWORD_HASH, credentials.findByUserId(user.getId()).orElseThrow().getPasswordHash());
    assertEquals(
        "STUDENT",
        jdbc.queryForObject(
            "SELECT role_code FROM app_user_role WHERE user_id = ?", String.class, user.getId()));
    assertTrue(pendingSignups.findByCanonicalEmail(email).isEmpty());
    assertFalse(confirmation.confirm(email, issued.code()));
  }

  @Test
  void googleIdentityIsLinkedOnlyAfterOtpConfirmation() {
    IssuedCode issued = savePendingSignup(Instant.now().plusSeconds(600));
    String subject = "google-" + UUID.randomUUID();
    attachGoogleClaim(subject, Instant.now().plusSeconds(600));
    String wrongCode = issued.code().equals("000000") ? "000001" : "000000";

    assertFalse(confirmation.confirm(email, wrongCode));
    assertTrue(identities.findByProviderAndProviderSubject("GOOGLE", subject).isEmpty());
    assertFalse(users.existsByCanonicalEmail(email));

    assertTrue(confirmation.confirm(email, issued.code()));

    var identity = identities.findByProviderAndProviderSubject("GOOGLE", subject).orElseThrow();
    assertEquals(
        users.findByCanonicalEmail(email).orElseThrow().getId(),
        identity.getApplicationUser().getId());
    assertTrue(pendingSignups.findByCanonicalEmail(email).isEmpty());
  }

  @Test
  void expiredGoogleClaimStillAllowsOrdinaryEmailSignup() {
    IssuedCode issued = savePendingSignup(Instant.now().plusSeconds(600));
    String subject = "google-" + UUID.randomUUID();
    attachGoogleClaim(subject, Instant.now().minusSeconds(1));

    assertTrue(confirmation.confirm(email, issued.code()));

    assertTrue(users.existsByCanonicalEmail(email));
    assertTrue(identities.findByProviderAndProviderSubject("GOOGLE", subject).isEmpty());
  }

  @Test
  void conflictingGoogleLinkRollsBackNewAccountAndLeavesSignupPending() {
    IssuedCode issued = savePendingSignup(Instant.now().plusSeconds(600));
    String subject = "google-" + UUID.randomUUID();
    attachGoogleClaim(subject, Instant.now().plusSeconds(600));
    var existing =
        users.saveAndFlush(
            new ApplicationUserEntity(
                "existing-" + email, "existing-" + email, "existing_" + username));
    try {
      identities.saveAndFlush(new AccountProviderIdentityEntity(existing, "GOOGLE", subject));

      assertThrows(
          GoogleIdentityAlreadyLinkedException.class,
          () -> confirmation.confirm(email, issued.code()));

      assertFalse(users.existsByCanonicalEmail(email));
      assertTrue(pendingSignups.findByCanonicalEmail(email).isPresent());
    } finally {
      users.deleteById(existing.getId());
    }
  }

  private void attachGoogleClaim(String subject, Instant expiresAt) {
    var pending = pendingSignups.findByCanonicalEmail(email).orElseThrow();
    pending.attachGoogleClaim(subject, expiresAt);
    pendingSignups.saveAndFlush(pending);
  }

  @Test
  void expiredCodeLeavesSignupPending() {
    IssuedCode issued = savePendingSignup(Instant.now().minusSeconds(1));

    assertFalse(confirmation.confirm(email, issued.code()));

    assertEquals(0, pendingSignups.findByCanonicalEmail(email).orElseThrow().getFailedAttempts());
    assertFalse(users.existsByCanonicalEmail(email));
  }

  @Test
  void commitsWrongAttemptsAndRejectsEvenTheCorrectCodeAfterFiveFailures() {
    IssuedCode issued = savePendingSignup(Instant.now().plus(10, ChronoUnit.MINUTES));
    String differentDigit = issued.code().startsWith("0") ? "1" : "0";
    String wrongCode = differentDigit + issued.code().substring(1);

    for (int attempt = 1; attempt <= 5; attempt++) {
      assertFalse(confirmation.confirm(email, wrongCode));
      assertEquals(
          attempt, pendingSignups.findByCanonicalEmail(email).orElseThrow().getFailedAttempts());
    }

    assertFalse(confirmation.confirm(email, issued.code()));
    assertEquals(5, pendingSignups.findByCanonicalEmail(email).orElseThrow().getFailedAttempts());
    assertFalse(users.existsByCanonicalEmail(email));
  }

  @Test
  void concurrentConfirmationsCanConsumeTheCodeOnlyOnce() throws Exception {
    IssuedCode issued = savePendingSignup(Instant.now().plus(10, ChronoUnit.MINUTES));
    CountDownLatch start = new CountDownLatch(1);

    try (var executor = Executors.newFixedThreadPool(2)) {
      var first =
          executor.submit(
              () -> {
                start.await();
                return confirmation.confirm(email, issued.code());
              });
      var second =
          executor.submit(
              () -> {
                start.await();
                return confirmation.confirm(email, issued.code());
              });
      start.countDown();

      assertTrue(first.get(10, TimeUnit.SECONDS) ^ second.get(10, TimeUnit.SECONDS));
    }

    assertTrue(users.existsByCanonicalEmail(email));
    assertTrue(pendingSignups.findByCanonicalEmail(email).isEmpty());
  }

  private IssuedCode savePendingSignup(Instant expiresAt) {
    UUID id = UUID.randomUUID();
    IssuedCode issued = otpCodes.issue(id);
    pendingSignups.saveAndFlush(
        new PendingSignupEntity(
            id,
            email,
            email,
            username,
            PASSWORD_HASH,
            issued.verifier(),
            expiresAt,
            Instant.now()));
    return issued;
  }
}
