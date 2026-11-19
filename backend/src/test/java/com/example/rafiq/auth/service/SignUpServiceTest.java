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

        signUpService.register(" Student@Example.edu ", "a-long-passphrase", "student_1");

        verify(accountWriter).create(
                "Student@Example.edu",
                "student@example.edu",
                "a-long-passphrase",
                "student_1"
        );
    }

    @Test
    void doesNotCreateAnotherUserOrCredentialForDuplicateEmail() {
        when(userRepository.existsByCanonicalEmail("student@example.edu"))
                .thenReturn(true);

        signUpService.register("STUDENT@example.edu", "a-long-passphrase", "student_2");

        verify(accountWriter, never()).create(
                "STUDENT@example.edu",
                "student@example.edu",
                "a-long-passphrase",
                "student_2"
        );
    }

    @Test
    void rejectsUsernameAlreadyInUseBeforeCallingWriter() {
        when(userRepository.existsByCanonicalEmail("student@example.edu"))
                .thenReturn(false);
        when(userRepository.existsByUsername("student_1"))
                .thenReturn(true);

        assertThrows(
                UsernameAlreadyTakenException.class,
                () -> signUpService.register(
                        "student@example.edu",
                        "a-long-passphrase",
                        "student_1"
                )
        );

        verify(accountWriter, never()).create(
                "student@example.edu",
                "student@example.edu",
                "a-long-passphrase",
                "student_1"
        );
    }

    @Test
    void convertsUsernameConstraintRaceToUsernameConflict() {
        when(userRepository.existsByCanonicalEmail("student@example.edu"))
                .thenReturn(false);
        when(userRepository.existsByUsername("student_1"))
                .thenReturn(false);
        doThrow(integrityViolation("unique_user_username"))
                .when(accountWriter).create(
                        "student@example.edu",
                        "student@example.edu",
                        "a-long-passphrase",
                        "student_1"
                );

        assertThrows(
                UsernameAlreadyTakenException.class,
                () -> signUpService.register(
                        "student@example.edu",
                        "a-long-passphrase",
                        "student_1"
                )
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
                "a-long-passphrase",
                "student_1"
        );

        assertDoesNotThrow(() -> signUpService.register(
                "student@example.edu",
                "a-long-passphrase",
                "student_1"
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
                "a-long-passphrase",
                "student_1"
        );

        DataIntegrityViolationException thrown = assertThrows(
                DataIntegrityViolationException.class,
                () -> signUpService.register("student@example.edu", "a-long-passphrase", "student_1")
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
