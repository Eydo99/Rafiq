package com.example.rafiq.auth.persistence;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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
}
