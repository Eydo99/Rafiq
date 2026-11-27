package com.example.rafiq.auth.service.mfa.totp;

import com.example.rafiq.auth.persistence.model.TotpFactorStatus;
import com.example.rafiq.auth.persistence.repository.PasswordCredentialRepository;
import com.example.rafiq.auth.persistence.repository.TotpFactorRepository;
import com.example.rafiq.auth.persistence.repository.TotpRecoveryCodeRepository;
import com.example.rafiq.auth.service.account.InvalidCredentialException;
import com.example.rafiq.auth.service.mfa.challenge.MfaLoginService;
import com.example.rafiq.auth.service.mfa.enrollment.TotpEnrollmentNotFoundException;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TotpManagementService {

  private final TotpFactorRepository totpRepo;
  private final TotpRecoveryCodeRepository recoveryCodeRepo;
  private final PasswordCredentialRepository passwordRepo;
  private final PasswordEncoder passwordEncoder;
  private final MfaLoginService mfaLoginService;

  public TotpManagementService(
      TotpFactorRepository factorRepository,
      TotpRecoveryCodeRepository recoveryCodeRepository,
      PasswordCredentialRepository passwordCredentialRepository,
      PasswordEncoder passwordEncoder,
      MfaLoginService mfaLoginService) {
    this.totpRepo = factorRepository;
    this.recoveryCodeRepo = recoveryCodeRepository;
    this.passwordRepo = passwordCredentialRepository;
    this.passwordEncoder = passwordEncoder;
    this.mfaLoginService = mfaLoginService;
  }

  // check that the totp factor is present and activated for a certain user
  @Transactional(readOnly = true)
  public boolean isEnabled(UUID userId) {
    return totpRepo
        .findById(userId)
        .filter(factor -> factor.getStatus() == TotpFactorStatus.ACTIVE)
        .isPresent();
  }

  @Transactional
  public void disable(UUID userId, String currentPassword, String code) {

    // get the password of the user
    var credential = passwordRepo.findByUserId(userId).orElseThrow(InvalidCredentialException::new);

    // check that the user's password match the given password
    if (!passwordEncoder.matches(currentPassword, credential.getPasswordHash())) {
      throw new InvalidCredentialException();
    }

    // check if  that the totp factor is even enabled
    if (!isEnabled(userId)) {
      throw new TotpEnrollmentNotFoundException();
    }

    // Require a current authenticator or unused recovery code before removing the factor.
    mfaLoginService.verify(userId, code);

    // remove the recovery codes for that user
    recoveryCodeRepo.deleteAllForUser(userId);

    // remove the totp factor for that user
    totpRepo.deleteById(userId);
  }
}
