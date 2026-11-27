package com.example.rafiq.auth.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.rafiq.auth.service.account.SignupAccountWriter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({SignupAccountWriter.class, SignupTransactionRollbackTest.FailingEncoderConfig.class})
class SignupTransactionRollbackTest {

  private static final String EMAIL = "signup-rollback-test@example.edu";
  private static final String USERNAME = "signup_rollback_test";

  @Autowired private SignupAccountWriter signupAccountWriter;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void rollsBackUserCredentialAndRoleAssignmentWhenPasswordEncodingFails() {
    assertThrows(
        IllegalStateException.class,
        () -> signupAccountWriter.create(EMAIL, EMAIL, "a-long-passphrase", USERNAME));

    assertEquals(0, countUsers());
    assertEquals(0, countCredentials());
    assertEquals(0, countRoleAssignments());
  }

  private int countUsers() {
    return jdbcTemplate.queryForObject(
        "SELECT count(*) FROM app_user WHERE canonical_email = ?", Integer.class, EMAIL);
  }

  private int countCredentials() {
    return jdbcTemplate.queryForObject(
        "SELECT count(*) FROM password_credential pc "
            + "JOIN app_user u ON u.id = pc.user_id "
            + "WHERE u.canonical_email = ?",
        Integer.class,
        EMAIL);
  }

  private int countRoleAssignments() {
    return jdbcTemplate.queryForObject(
        "SELECT count(*) FROM app_user_role ur "
            + "JOIN app_user u ON u.id = ur.user_id "
            + "WHERE u.canonical_email = ?",
        Integer.class,
        EMAIL);
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class FailingEncoderConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
      return new PasswordEncoder() {
        @Override
        public String encode(CharSequence rawPassword) {
          throw new IllegalStateException("Simulated password encoder failure");
        }

        @Override
        public boolean matches(CharSequence rawPassword, String encodedPassword) {
          return false;
        }
      };
    }
  }
}
