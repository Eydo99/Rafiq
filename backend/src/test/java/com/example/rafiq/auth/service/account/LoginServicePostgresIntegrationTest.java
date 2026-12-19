package com.example.rafiq.auth.service.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.rafiq.auth.config.PasswordEncodingConfig;
import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.entity.PasswordCredentialEntity;
import com.example.rafiq.auth.persistence.entity.RoleEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.PasswordCredentialRepository;
import com.example.rafiq.auth.persistence.repository.RoleRepository;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({LoginService.class, PasswordEncodingConfig.class})
class LoginServicePostgresIntegrationTest {

  private static final String EMAIL = "login-integration@example.edu";
  private static final String USERNAME = "login_integration";
  private static final String RAW_PASSWORD = "login-integration-passphrase";

  @Autowired private ApplicationUserRepository userRepository;

  @Autowired private PasswordCredentialRepository passwordCredentialRepository;

  @Autowired private RoleRepository roleRepository;

  @Autowired private PasswordEncoder passwordEncoder;

  @Autowired private LoginService loginService;

  @Test
  void loadsAccountCredentialAndRolesFromPostgresForCanonicalEmail() {
    ApplicationUserEntity user = createAccountWithPassword();

    AuthenticatedAccount authenticatedAccount =
        loginService.login("  LOGIN-INTEGRATION@EXAMPLE.EDU  ", RAW_PASSWORD);

    assertEquals(user.getId(), authenticatedAccount.userId());
    assertEquals(USERNAME, authenticatedAccount.username());
    assertEquals(Set.of("STUDENT"), authenticatedAccount.roleCodes());
  }

  @Test
  void rejectsWrongPasswordForAccountLoadedFromPostgres() {
    createAccountWithPassword();

    InvalidCredentialException exception =
        assertThrows(
            InvalidCredentialException.class,
            () -> loginService.login(EMAIL, "incorrect-password"));

    assertEquals("Email or password are not correct", exception.getMessage());
  }

  @Test
  void rejectsUnknownEmailWithSameFailureAsWrongPassword() {
    InvalidCredentialException exception =
        assertThrows(
            InvalidCredentialException.class,
            () -> loginService.login("unknown-login@example.edu", "any-password"));

    assertEquals("Email or password are not correct", exception.getMessage());
  }

  private ApplicationUserEntity createAccountWithPassword() {
    RoleEntity studentRole = roleRepository.findById("STUDENT").orElseThrow();
    ApplicationUserEntity user = new ApplicationUserEntity(EMAIL, EMAIL, USERNAME);
    user.addRole(studentRole);
    ApplicationUserEntity savedUser = userRepository.saveAndFlush(user);

    String passwordHash = passwordEncoder.encode(RAW_PASSWORD);
    passwordCredentialRepository.saveAndFlush(
        new PasswordCredentialEntity(savedUser, passwordHash));

    return savedUser;
  }
}
