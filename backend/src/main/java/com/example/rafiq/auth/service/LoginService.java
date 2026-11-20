package com.example.rafiq.auth.service;

import com.example.rafiq.auth.persistence.*;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginService {

  private final ApplicationUserRepository userRepo;
  private final PasswordCredentialRepository passwordRepo;
  private final PasswordEncoder encoder;
  private final String dummyPasswordHash;

  public LoginService(
      ApplicationUserRepository userRepo,
      PasswordCredentialRepository passwordRepo,
      PasswordEncoder encoder) {
    this.userRepo = userRepo;
    this.passwordRepo = passwordRepo;
    this.encoder = encoder;
    this.dummyPasswordHash = encoder.encode(UUID.randomUUID().toString());
  }

  // The read-only transaction lets the service safely read the user’s lazy-loaded roles before
  // returning
  @Transactional(readOnly = true)
  public AuthenticatedAccount login(String email, String password) {
    String canonicalEmail = email.trim().toLowerCase(Locale.ROOT);

    Optional<ApplicationUserEntity> userOptional = userRepo.findByCanonicalEmail(canonicalEmail);

    // for security purposes so that hacker cannot know which is unknown from speed
    if (userOptional.isEmpty()) {
      encoder.matches(password, dummyPasswordHash);
      throw new InvalidCredentialException();
    }

    ApplicationUserEntity user = userOptional.get();

    Optional<PasswordCredentialEntity> credentialOptional = passwordRepo.findByUserId(user.getId());

    if (credentialOptional.isEmpty()) {
      encoder.matches(password, dummyPasswordHash);
      throw new InvalidCredentialException();
    }

    PasswordCredentialEntity userCredential = credentialOptional.get();

    if (!encoder.matches(password, userCredential.getPasswordHash())) {
      throw new InvalidCredentialException();
    }

    Set<String> roleCodes =
        user.getRoles().stream()
            .map(RoleEntity::getRoleCode)
            .collect(Collectors.toUnmodifiableSet());

    return new AuthenticatedAccount(user.getId(), user.getUsername(), roleCodes);
  }
}
