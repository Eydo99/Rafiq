package com.example.rafiq.auth.service;

import com.example.rafiq.auth.persistence.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.ApplicationUserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class SignUpService {

    private final ApplicationUserRepository userRepo;
    private final SignupAccountWriter accountWriter;

    public SignUpService(ApplicationUserRepository userRepo, SignupAccountWriter accountWriter) {
        this.userRepo = userRepo;
        this.accountWriter = accountWriter;
    }

    public void register(String email, String password) {
        String originalEmail = email.trim();
        String canonicalEmail = canonicalizeEmail(originalEmail);

        if (userRepo.existsByCanonicalEmail(canonicalEmail)) {
            return;
        }

        try {
            accountWriter.create(originalEmail, canonicalEmail, password);
        } catch (DataIntegrityViolationException exception) {
            if (isCanonicalEmailUniqueViolation(exception)) {
                return;
            }
            throw exception;
        }
    }

    private String canonicalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }


    private boolean isCanonicalEmailUniqueViolation(
            DataIntegrityViolationException exception
    ) {
        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof org.hibernate.exception.ConstraintViolationException hibernateException) {
                return "unique_user_canonical_email".equals(
                        hibernateException.getConstraintName()
                );
            }

            cause = cause.getCause();
        }

        return false;
    }
}
