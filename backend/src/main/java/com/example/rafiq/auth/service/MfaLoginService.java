package com.example.rafiq.auth.service;

import com.example.rafiq.auth.persistence.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.RoleEntity;
import com.example.rafiq.auth.persistence.TotpFactorEntity;
import com.example.rafiq.auth.persistence.TotpFactorRepository;
import com.example.rafiq.auth.persistence.TotpFactorStatus;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MfaLoginService {

  private static final String INVALID_CODE_MESSAGE = "The authenticator code is invalid";

  private final ApplicationUserRepository userRepo;
  private final TotpFactorRepository factorRepo;
  private final TotpSecretProtector secretProtector;
  private final TotpCodeService totpCodeService;

  public MfaLoginService(
      ApplicationUserRepository userRepository,
      TotpFactorRepository factorRepository,
      TotpSecretProtector secretProtector,
      TotpCodeService totpCodeService) {
    this.userRepo = userRepository;
    this.factorRepo = factorRepository;
    this.secretProtector = secretProtector;
    this.totpCodeService = totpCodeService;
  }

  @Transactional
  public AuthenticatedAccount verify(UUID userId, String code) {

    // Load the user’s TOTP factor and require it to be ACTIVE.
    TotpFactorEntity factor =
        factorRepo
            .findById(userId)
            .filter(existing -> existing.getStatus() == TotpFactorStatus.ACTIVE)
            .orElseThrow(this::invalidCode);

    // Decrypt the stored secret.
    String secret = secretProtector.decrypt(factor.getEncryptedSecretCypherText());

    // Call findMatchingTimeStep(secret, code). Reject if it returns empty.
    var matchingStep = totpCodeService.findMatchingTimeStep(secret, code);
    if (matchingStep.isEmpty()) {
      throw invalidCode();
    }

    // Call markStepUsedIfNewer(userId, step, ACTIVE). Reject unless it returns 1; that’s the replay
    // check
    int updatedRows =
        factorRepo.markStepUsedIfNewer(userId, matchingStep.getAsLong(), TotpFactorStatus.ACTIVE);
    if (updatedRows != 1) {
      throw invalidCode();
    }

    // The atomic update clears the persistence context, so reload the account afterward.
    ApplicationUserEntity user =
        userRepo.findById(userId).orElseThrow(InvalidCredentialException::new);

    // 1. Load the user’s roles and return an AuthenticatedAccount.
    Set<String> roleCodes =
        user.getRoles().stream()
            .map(RoleEntity::getRoleCode)
            .collect(Collectors.toUnmodifiableSet());

    return new AuthenticatedAccount(user.getId(), user.getUsername(), roleCodes);
  }

  private InvalidTotpCodeException invalidCode() {
    return new InvalidTotpCodeException(INVALID_CODE_MESSAGE);
  }
}
