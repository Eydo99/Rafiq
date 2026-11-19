package com.example.rafiq.auth.service;

import com.example.rafiq.auth.persistence.ApplicationUserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SignUpServiceTest {

    private ApplicationUserRepository userRepository;
    private SignupAccountWriter accountWriter;
    private SignUpService signUpService;

    @BeforeEach
    void setUp() {
        userRepository = mock(ApplicationUserRepository.class);
        accountWriter = mock(SignupAccountWriter.class);
        signUpService = new SignUpService(
                userRepository,
                accountWriter
        );
    }

    @Test
    void sendsNewEmailToTransactionalWriter() {
        when(userRepository.existsByCanonicalEmail("student@example.edu"))
                .thenReturn(false);

        signUpService.register(" Student@Example.edu ", "a-long-passphrase");

        verify(accountWriter).create(
                "Student@Example.edu",
                "student@example.edu",
                "a-long-passphrase"
        );
    }

    @Test
    void doesNotCreateAnotherUserOrCredentialForDuplicateEmail() {
        when(userRepository.existsByCanonicalEmail("student@example.edu"))
                .thenReturn(true);

        signUpService.register("STUDENT@example.edu", "a-long-passphrase");

        verify(accountWriter, never()).create(
                "STUDENT@example.edu",
                "student@example.edu",
                "a-long-passphrase"
        );
    }

    @Test
    void treatsCanonicalEmailConstraintViolationAsDuplicateSignup() {
        when(userRepository.existsByCanonicalEmail("student@example.edu"))
                .thenReturn(false);
        doThrow(integrityViolation("unique_user_canonical_email"))
                .when(accountWriter).create(
                "student@example.edu",
                "student@example.edu",
                "a-long-passphrase"
        );

        assertDoesNotThrow(() -> signUpService.register(
                "student@example.edu",
                "a-long-passphrase"
        ));
    }

    @Test
    void rethrowsIntegrityViolationForDifferentConstraint() {
        when(userRepository.existsByCanonicalEmail("student@example.edu"))
                .thenReturn(false);
        DataIntegrityViolationException unrelatedViolation =
                integrityViolation("some_other_constraint");
        doThrow(unrelatedViolation)
                .when(accountWriter).create(
                "student@example.edu",
                "student@example.edu",
                "a-long-passphrase"
        );

        DataIntegrityViolationException thrown = assertThrows(
                DataIntegrityViolationException.class,
                () -> signUpService.register("student@example.edu", "a-long-passphrase")
        );

        org.junit.jupiter.api.Assertions.assertSame(unrelatedViolation, thrown);
    }

    private DataIntegrityViolationException integrityViolation(String constraintName) {
        ConstraintViolationException hibernateException = new ConstraintViolationException(
                "constraint violation",
                new SQLException("constraint violation"),
                constraintName
        );
        return new DataIntegrityViolationException("database constraint violation", hibernateException);
    }
}
