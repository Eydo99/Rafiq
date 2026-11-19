package com.example.rafiq.auth.service;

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

    public void register(String email, String password, String username) {
        String originalEmail = email.trim();
        String canonicalEmail = canonicalizeEmail(originalEmail);

        if (userRepo.existsByCanonicalEmail(canonicalEmail)) {
            return;
        }

        if(userRepo.existsByUsername(username)) {
            throw new UsernameAlreadyTakenException();
        }

        try {
            accountWriter.create(originalEmail, canonicalEmail, password, username);
        } catch (DataIntegrityViolationException exception) {

            String constraintName=getConstraintName(exception);
            if("unique_user_canonical_email".equals(constraintName)) return;
            if("unique_user_username".equals(constraintName)) throw new UsernameAlreadyTakenException();
            throw  exception;
        }
    }

    private String canonicalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String getConstraintName(Throwable exception) {
        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof org.hibernate.exception.ConstraintViolationException violation) {
                return violation.getConstraintName();
            }
            cause = cause.getCause();
        }

        return null;
    }
}
