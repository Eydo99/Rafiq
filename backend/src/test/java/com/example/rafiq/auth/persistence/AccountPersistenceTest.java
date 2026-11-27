package com.example.rafiq.auth.persistence;

import static org.junit.jupiter.api.Assertions.*;

import com.example.rafiq.auth.config.PasswordEncodingConfig;
import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.entity.PasswordCredentialEntity;
import com.example.rafiq.auth.persistence.entity.RoleEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.PasswordCredentialRepository;
import com.example.rafiq.auth.service.account.SignupAccountWriter;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({SignupAccountWriter.class, PasswordEncodingConfig.class})
class AccountPersistenceTest {

  @Autowired private ApplicationUserRepository userRepository;

  @Autowired private PasswordCredentialRepository credentialRepository;

  @Autowired private SignupAccountWriter signupAccountWriter;

  @Autowired private PasswordEncoder passwordEncoder;

  @Test
  void savesUserAndPasswordCredential() {
    ApplicationUserEntity user =
        new ApplicationUserEntity("student@example.edu", "student@example.edu", "student_1");
    ApplicationUserEntity savedUser = userRepository.saveAndFlush(user);

    PasswordCredentialEntity credential =
        new PasswordCredentialEntity(savedUser, "test-hash-value");
    credentialRepository.saveAndFlush(credential);

    PasswordCredentialEntity loadedCredential =
        credentialRepository.findById(savedUser.getId()).orElseThrow();

    assertNotNull(savedUser.getId());
    assertEquals(savedUser.getId(), loadedCredential.getUserId());
    assertEquals("test-hash-value", loadedCredential.getPasswordHash());
    assertEquals("student_1", savedUser.getUsername());
  }

  @Test
  void rejectsDuplicateCanonicalEmail() {
    userRepository.saveAndFlush(
        new ApplicationUserEntity("student@example.edu", "student@example.edu", "student_1"));

    ApplicationUserEntity duplicate =
        new ApplicationUserEntity("STUDENT@example.edu", "student@example.edu", "student_2");

    assertThrows(
        DataIntegrityViolationException.class, () -> userRepository.saveAndFlush(duplicate));
  }

  @Test
  void storesPasswordHashAndAssignsStudentRole() {
    String rawPassword = "integration-test-passphrase";
    String email = "signup-integration@example.edu";
    String username = "signup_test";

    signupAccountWriter.create(email, email, rawPassword, username);

    ApplicationUserEntity savedUser = userRepository.findByCanonicalEmail(email).orElseThrow();
    PasswordCredentialEntity savedCredential =
        credentialRepository.findByUserId(savedUser.getId()).orElseThrow();
    Set<String> roleCodes =
        savedUser.getRoles().stream().map(RoleEntity::getRoleCode).collect(Collectors.toSet());

    assertEquals(username, savedUser.getUsername());
    assertEquals(Set.of("STUDENT"), roleCodes);
    assertNotEquals(rawPassword, savedCredential.getPasswordHash());
    assertTrue(passwordEncoder.matches(rawPassword, savedCredential.getPasswordHash()));
  }

  @Test
  void rejectsDuplicateUsername() {
    userRepository.saveAndFlush(
        new ApplicationUserEntity("first@example.edu", "first@example.edu", "Rafiq"));

    ApplicationUserEntity duplicateUsername =
        new ApplicationUserEntity("second@example.edu", "second@example.edu", "Rafiq");

    assertThrows(
        DataIntegrityViolationException.class,
        () -> userRepository.saveAndFlush(duplicateUsername));
  }

  @Test
  void treatsUsernameUniquenessAsCaseSensitive() {
    userRepository.saveAndFlush(
        new ApplicationUserEntity("upper@example.edu", "upper@example.edu", "Rafiq"));

    ApplicationUserEntity lowercaseUsername =
        new ApplicationUserEntity("lower@example.edu", "lower@example.edu", "rafiq");

    assertNotNull(userRepository.saveAndFlush(lowercaseUsername).getId());
  }
}
