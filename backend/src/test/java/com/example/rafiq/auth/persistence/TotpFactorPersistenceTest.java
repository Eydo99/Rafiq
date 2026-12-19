package com.example.rafiq.auth.persistence;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.entity.TotpFactorEntity;
import com.example.rafiq.auth.persistence.model.TotpFactorStatus;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.TotpFactorRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TotpFactorPersistenceTest {

  @Autowired private ApplicationUserRepository userRepository;
  @Autowired private TotpFactorRepository factorRepository;
  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  void persistsPendingFactorAndMapsItToActiveState() {
    ApplicationUserEntity user =
        userRepository.saveAndFlush(
            new ApplicationUserEntity(
                "totp-persistence@example.edu", "totp-persistence@example.edu", "totp_test"));
    byte[] encryptedSecret = new byte[] {1, 2, 3, 4, 5};
    Instant expiresAt = Instant.now().plusSeconds(600);

    TotpFactorEntity factor =
        factorRepository.saveAndFlush(new TotpFactorEntity(user, encryptedSecret, expiresAt));

    TotpFactorEntity pending = factorRepository.findById(user.getId()).orElseThrow();
    assertEquals(TotpFactorStatus.PENDING, pending.getStatus());
    assertEquals(expiresAt, pending.getPendingExpiresAt());
    assertArrayEquals(encryptedSecret, pending.getEncryptedSecretCypherText());

    factor.activate(Instant.now());
    factorRepository.saveAndFlush(factor);

    TotpFactorEntity active = factorRepository.findById(user.getId()).orElseThrow();
    assertEquals(TotpFactorStatus.ACTIVE, active.getStatus());
    assertNull(active.getPendingExpiresAt());

    String storedStatus =
        jdbcTemplate.queryForObject(
            "select status from user_totp_factor where user_id = ?", String.class, user.getId());
    assertEquals("ACTIVE", storedStatus);
  }

  @Test
  void acceptsOnlyANewerTimeStepForAnActiveFactor() {
    ApplicationUserEntity user = createUser("totp-replay-test");
    saveActiveFactor(user);

    assertEquals(
        1, factorRepository.markStepUsedIfNewer(user.getId(), 100L, TotpFactorStatus.ACTIVE));
    assertEquals(
        0, factorRepository.markStepUsedIfNewer(user.getId(), 100L, TotpFactorStatus.ACTIVE));
    assertEquals(
        0, factorRepository.markStepUsedIfNewer(user.getId(), 99L, TotpFactorStatus.ACTIVE));

    Long storedStep =
        jdbcTemplate.queryForObject(
            "select last_used_step from user_totp_factor where user_id = ?",
            Long.class,
            user.getId());
    assertEquals(100L, storedStep);
  }

  @Test
  void doesNotConsumeATimeStepForAPendingFactor() {
    ApplicationUserEntity user = createUser("totp-pending-replay-test");
    factorRepository.saveAndFlush(
        new TotpFactorEntity(user, new byte[] {9, 8, 7}, Instant.now().plusSeconds(600)));

    assertEquals(
        0, factorRepository.markStepUsedIfNewer(user.getId(), 100L, TotpFactorStatus.ACTIVE));

    Long storedStep =
        jdbcTemplate.queryForObject(
            "select last_used_step from user_totp_factor where user_id = ?",
            Long.class,
            user.getId());
    assertNull(storedStep);
  }

  private ApplicationUserEntity createUser(String usernamePrefix) {
    String uniqueSuffix = java.util.UUID.randomUUID().toString();
    String email = usernamePrefix + "-" + uniqueSuffix + "@example.edu";
    return userRepository.saveAndFlush(new ApplicationUserEntity(email, email, "totp_test"));
  }

  private void saveActiveFactor(ApplicationUserEntity user) {
    Instant now = Instant.now();
    TotpFactorEntity factor =
        new TotpFactorEntity(user, new byte[] {1, 2, 3}, now.plusSeconds(600));
    factor.activate(now);
    factorRepository.saveAndFlush(factor);
  }
}
