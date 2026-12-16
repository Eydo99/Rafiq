package com.example.rafiq.auth.service.account;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.entity.PasswordCredentialEntity;
import com.example.rafiq.auth.persistence.entity.RoleEntity;
import com.example.rafiq.auth.persistence.model.TotpFactorStatus;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.PasswordCredentialRepository;
import com.example.rafiq.auth.persistence.repository.TotpFactorRepository;
import com.example.rafiq.auth.service.mfa.challenge.MfaChallengeRequiredException;
import com.example.rafiq.auth.service.mfa.challenge.MfaEnrollmentRequiredException;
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
  private final TotpFactorRepository totpRepo;
  private final PasswordEncoder encoder;
  private final String dummyPasswordHash;

  public LoginService(
      ApplicationUserRepository userRepo,
      PasswordCredentialRepository passwordRepo,
      TotpFactorRepository totpRepo,
      PasswordEncoder encoder) {
    this.userRepo = userRepo;
    this.passwordRepo = passwordRepo;
    this.totpRepo = totpRepo;
    this.encoder = encoder;
    this.dummyPasswordHash = encoder.encode(UUID.randomUUID().toString());
  }

  // The read-only transaction lets the service safely read the user’s lazy-loaded roles before
  // returning
  @Transactional(readOnly = true)
  public AuthenticatedAccount login(String email, String password) {

    // get canonical email of logging in user
    String canonicalEmail = email.trim().toLowerCase(Locale.ROOT);

    // get the id using the canonical email
    Optional<ApplicationUserEntity> userOptional = userRepo.findByCanonicalEmail(canonicalEmail);

    // for security purposes so that hacker cannot know which is unknown from speed

    // if user is not registered throw error
    if (userOptional.isEmpty()) {
      encoder.matches(password, dummyPasswordHash);
      throw new InvalidCredentialException();
    }

    // user is registered
    ApplicationUserEntity user = userOptional.get();

    // get user's password using his id
    Optional<PasswordCredentialEntity> credentialOptional = passwordRepo.findByUserId(user.getId());

    // if pass is empty for any reason throw error
    if (credentialOptional.isEmpty()) {
      encoder.matches(password, dummyPasswordHash);
      throw new InvalidCredentialException();
    }

    // password is present for this user
    PasswordCredentialEntity userCredential = credentialOptional.get();

    // if given password doesn't match the saved password throw error
    if (!encoder.matches(password, userCredential.getPasswordHash())) {
      throw new InvalidCredentialException();
    }

    // Any account with an active TOTP factor must complete MFA after password verification.
    return applyMfaPolicy(user);
  }

  // Continues sign-in after the OIDC callback has resolved a linked local account.
  @Transactional(readOnly = true)
  public AuthenticatedAccount loginVerifiedGoogleAccount(UUID userId) {
    return applyMfaPolicy(userRepo.findById(userId).orElseThrow(InvalidCredentialException::new));
  }

  private AuthenticatedAccount applyMfaPolicy(ApplicationUserEntity user) {

    // get the user roles
    Set<String> roleCodes =
        user.getRoles().stream()
            .map(RoleEntity::getRoleCode)
            .collect(Collectors.toUnmodifiableSet());

    // Any account with an active TOTP factor must complete MFA after primary authentication.
    var activeFactor =
        totpRepo
            .findById(user.getId())
            .filter(factor -> factor.getStatus() == TotpFactorStatus.ACTIVE);

    // Active authenticator:Require an MFA challenge.
    if (activeFactor.isPresent()) {
      throw new MfaChallengeRequiredException(user.getId());
    }

    // Admins must enroll an authenticator before they can receive a full session.
    if (roleCodes.contains("ADMIN")) {
      throw new MfaEnrollmentRequiredException(user.getId());
    }

    // Return the local account and its roles so the browser session can be created.
    return new AuthenticatedAccount(user.getId(), user.getUsername(), roleCodes);
  }
}
