package com.example.rafiq.auth.service;

import com.example.rafiq.auth.persistence.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.PasswordCredentialEntity;
import com.example.rafiq.auth.persistence.PasswordCredentialRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SignupAccountWriter {

    private final ApplicationUserRepository userRepo;
    private final PasswordCredentialRepository passwordRepo;
    private final PasswordEncoder passwordEncoder;

    public SignupAccountWriter(
            ApplicationUserRepository userRepo,
            PasswordCredentialRepository passwordRepo,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepo = userRepo;
        this.passwordRepo = passwordRepo;
        this.passwordEncoder = passwordEncoder;
    }

    /*
    @Transactional keeps the user and credential saves together:
    if either fails, both roll back. The database’s unique constraint is still the final protection if two requests race;
    any duplicate outcome must keep the same public response.
     */
    @Transactional
    public void create(String originalEmail, String canonicalEmail, String password) {
        ApplicationUserEntity user = userRepo.saveAndFlush(
                new ApplicationUserEntity(originalEmail, canonicalEmail)
        );

        String passwordHash = passwordEncoder.encode(password);
        passwordRepo.save(new PasswordCredentialEntity(user, passwordHash));
    }
}
