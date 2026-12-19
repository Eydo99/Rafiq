package com.example.rafiq.auth.service.mfa.challenge;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.entity.RoleEntity;
import com.example.rafiq.auth.persistence.entity.TotpFactorEntity;
import com.example.rafiq.auth.persistence.model.TotpFactorStatus;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.TotpFactorRepository;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.account.InvalidCredentialException;
import com.example.rafiq.auth.service.mfa.recovery.RecoveryCodeService;
import com.example.rafiq.auth.service.mfa.totp.InvalidTotpCodeException;
import com.example.rafiq.auth.service.mfa.totp.TotpCodeService;
import com.example.rafiq.auth.service.mfa.totp.TotpSecretProtector;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MfaLoginService {

  private static final String INVALID_CODE_MESSAGE =
      "The authenticator or recovery code is invalid";

  private final ApplicationUserRepository userRepo;
  private final TotpFactorRepository factorRepo;
  private final TotpSecretProtector secretProtector;
  private final TotpCodeService totpCodeService;
  private final RecoveryCodeService recoveryCodeService;

  public MfaLoginService(
      ApplicationUserRepository userRepository,
      TotpFactorRepository factorRepository,
      TotpSecretProtector secretProtector,
      TotpCodeService totpCodeService,
      RecoveryCodeService recoveryCodeService) {
    this.userRepo = userRepository;
    this.factorRepo = factorRepository;
    this.secretProtector = secretProtector;
    this.totpCodeService = totpCodeService;
    this.recoveryCodeService = recoveryCodeService;
  }

  @Transactional
  public AuthenticatedAccount verify(UUID userId, String code) {

    // Load the user’s TOTP factor and require it to be ACTIVE.
    TotpFactorEntity factor =
        factorRepo
            .findById(userId)
            .filter(existing -> existing.getStatus() == TotpFactorStatus.ACTIVE)
            .orElseThrow(this::invalidCode);

    boolean verified;
    if (code != null && code.matches("[0-9]{6}")) {
      verified = verifyTotp(userId, factor, code);
    } else {
      verified = recoveryCodeService.verifyAndConsume(userId, code);
    }

    if (!verified) {
      throw invalidCode();
    }

    // The atomic update clears the persistence context, so reload the account afterward.
    ApplicationUserEntity user =
        userRepo.findById(userId).orElseThrow(InvalidCredentialException::new);

    // Load the user’s roles and return an AuthenticatedAccount.
    Set<String> roleCodes =
        user.getRoles().stream()
            .map(RoleEntity::getRoleCode)
            .collect(Collectors.toUnmodifiableSet());

    return new AuthenticatedAccount(user.getId(), user.getUsername(), roleCodes);
  }

  private boolean verifyTotp(UUID userId, TotpFactorEntity factor, String code) {
    // Decrypt the stored secret.
    String secret = secretProtector.decrypt(factor.getEncryptedSecretCypherText());

    // Call findMatchingTimeStep(secret, code). Reject if it returns empty.
    var matchingStep = totpCodeService.findMatchingTimeStep(secret, code);
    if (matchingStep.isEmpty()) {
      return false;
    }

    // Call markStepUsedIfNewer(userId, step, ACTIVE). Reject unless it returns 1; that’s the replay
    // check
    int updatedRows =
        factorRepo.markStepUsedIfNewer(userId, matchingStep.getAsLong(), TotpFactorStatus.ACTIVE);
    return updatedRows == 1;
  }

  private InvalidTotpCodeException invalidCode() {
    return new InvalidTotpCodeException(INVALID_CODE_MESSAGE);
  }
}
