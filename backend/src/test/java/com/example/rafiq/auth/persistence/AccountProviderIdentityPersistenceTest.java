package com.example.rafiq.auth.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.rafiq.auth.persistence.entity.AccountProviderIdentityEntity;
import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.AccountProviderIdentityRepository;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import jakarta.persistence.EntityManager;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AccountProviderIdentityPersistenceTest {

  @Autowired private ApplicationUserRepository userRepository;
  @Autowired private AccountProviderIdentityRepository providerIdentityRepository;
  @Autowired private EntityManager entityManager;
  @Autowired private JdbcTemplate jdbc;

  @Test
  void savesAndFindsTwoProviderLinksForTheSameUser() {
    UUID userId = createUser("provider_multi");
    ApplicationUserEntity user = userRepository.getReferenceById(userId);
    UUID googleLinkId =
        providerIdentityRepository
            .saveAndFlush(new AccountProviderIdentityEntity(user, "GOOGLE", "google-multi"))
            .getId();
    UUID microsoftLinkId =
        providerIdentityRepository
            .saveAndFlush(new AccountProviderIdentityEntity(user, "MICROSOFT", "microsoft-multi"))
            .getId();

    entityManager.clear();

    AccountProviderIdentityEntity googleLink =
        providerIdentityRepository
            .findByProviderAndProviderSubject("GOOGLE", "google-multi")
            .orElseThrow();
    AccountProviderIdentityEntity microsoftLink =
        providerIdentityRepository
            .findByProviderAndProviderSubject("MICROSOFT", "microsoft-multi")
            .orElseThrow();

    assertNotEquals(googleLinkId, microsoftLinkId);
    assertEquals(googleLinkId, googleLink.getId());
    assertEquals(microsoftLinkId, microsoftLink.getId());
    assertEquals(userId, googleLink.getApplicationUser().getId());
    assertEquals(userId, microsoftLink.getApplicationUser().getId());
  }

  @Test
  void savesProviderIdentityForExistingUser() {
    UUID userId = createUser("provider_student");

    assertEquals(1, linkGoogleIdentity(userId, "google-subject-123"));
    assertEquals(
        userId,
        jdbc.queryForObject(
            """
            SELECT user_id
            FROM account_provider_identity
            WHERE provider = ? AND provider_subject = ?
            """,
            UUID.class,
            "GOOGLE",
            "google-subject-123"));
  }

  @Test
  void rejectsSameProviderSubjectForAnotherUser() {
    UUID firstUserId = createUser("provider_first");
    UUID secondUserId = createUser("provider_second");
    linkGoogleIdentity(firstUserId, "google-subject-456");

    assertThrows(
        DuplicateKeyException.class, () -> linkGoogleIdentity(secondUserId, "google-subject-456"));
  }

  private UUID createUser(String username) {
    String email = username + "@example.test";
    return userRepository.saveAndFlush(new ApplicationUserEntity(email, email, username)).getId();
  }

  private int linkGoogleIdentity(UUID userId, String subject) {
    return jdbc.update(
        """
        INSERT INTO account_provider_identity (user_id, provider, provider_subject)
        VALUES (?, ?, ?)
        """,
        userId,
        "GOOGLE",
        subject);
  }
}
