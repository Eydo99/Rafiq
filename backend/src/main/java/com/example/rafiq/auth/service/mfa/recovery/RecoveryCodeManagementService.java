package com.example.rafiq.auth.service.mfa.recovery;

import com.example.rafiq.auth.persistence.repository.PasswordCredentialRepository;
import com.example.rafiq.auth.service.account.InvalidCredentialException;
import com.example.rafiq.auth.service.mfa.challenge.MfaLoginService;
import java.util.List;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
it rechecks the password, verifies and consumes a TOTP or unused recovery code, then replaces the code set
 */
@Service
public class RecoveryCodeManagementService {

  private final PasswordCredentialRepository passwordCredentialRepository;
  private final PasswordEncoder passwordEncoder;
  private final MfaLoginService mfaLoginService;
  private final RecoveryCodeService recoveryCodeService;

  public RecoveryCodeManagementService(
      PasswordCredentialRepository passwordCredentialRepository,
      PasswordEncoder passwordEncoder,
      MfaLoginService mfaLoginService,
      RecoveryCodeService recoveryCodeService) {
    this.passwordCredentialRepository = passwordCredentialRepository;
    this.passwordEncoder = passwordEncoder;
    this.mfaLoginService = mfaLoginService;
    this.recoveryCodeService = recoveryCodeService;
  }

  @Transactional
  public List<String> regenerate(UUID userId, String currentPassword, String mfaCode) {

    var credential =
        passwordCredentialRepository
            .findByUserId(userId)
            .orElseThrow(InvalidCredentialException::new);

    if (!passwordEncoder.matches(currentPassword, credential.getPasswordHash())) {
      throw new InvalidCredentialException();
    }

    // Verifies the active factor and consumes a TOTP step or recovery code.
    mfaLoginService.verify(userId, mfaCode);

    // Replaces the old set and returns the new codes for one-time display.
    return recoveryCodeService.generateNewSet(userId);
  }
}
