package com.example.rafiq.auth.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class AccountPersistenceTest {

    @Autowired
    private ApplicationUserRepository userRepository;

    @Autowired
    private PasswordCredentialRepository credentialRepository;

    @Test
    void savesUserAndPasswordCredential() {
        ApplicationUserEntity user = new ApplicationUserEntity(
                "student@example.edu",
                "student@example.edu"
        );
        ApplicationUserEntity savedUser = userRepository.saveAndFlush(user);

        PasswordCredentialEntity credential =
                new PasswordCredentialEntity(savedUser, "test-hash-value");
        credentialRepository.saveAndFlush(credential);

        PasswordCredentialEntity loadedCredential =
                credentialRepository.findById(savedUser.getId()).orElseThrow();

        assertNotNull(savedUser.getId());
        assertEquals(savedUser.getId(), loadedCredential.getUserId());
        assertEquals("test-hash-value", loadedCredential.getPasswordHash());
    }

    @Test
    void rejectsDuplicateCanonicalEmail() {
        userRepository.saveAndFlush(
                new ApplicationUserEntity("student@example.edu", "student@example.edu")
        );

        ApplicationUserEntity duplicate =
                new ApplicationUserEntity("STUDENT@example.edu", "student@example.edu");

        assertThrows(
                DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(duplicate)
        );
    }
}