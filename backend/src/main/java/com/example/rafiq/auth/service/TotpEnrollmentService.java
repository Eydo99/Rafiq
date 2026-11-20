package com.example.rafiq.auth.service;

import com.example.rafiq.auth.persistence.*;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TotpEnrollmentService {

  private static final int DURATION_MINUTES = 10;

  private final ApplicationUserRepository userRepo;
  private final PasswordCredentialRepository passwordRepo;
  private final TotpFactorRepository totpFactorRepo;
  private final PasswordEncoder passwordEncoder;
  private final TotpCodeService totpCodeService;
  private final TotpSecretProtector totpSecretProtector;

  public TotpEnrollmentService(
      ApplicationUserRepository userRepo,
      PasswordCredentialRepository passwordRepo,
      TotpFactorRepository totpFactorRepo,
      PasswordEncoder passwordEncoder,
      TotpCodeService totpCodeService,
      TotpSecretProtector totpSecretProtector) {
    this.userRepo = userRepo;
    this.passwordRepo = passwordRepo;
    this.totpFactorRepo = totpFactorRepo;
    this.passwordEncoder = passwordEncoder;
    this.totpCodeService = totpCodeService;
    this.totpSecretProtector = totpSecretProtector;
  }

  @Transactional
  public EnrollmentSetup startEnrollment(UUID authUserId, String currentPass) {

    // Recheck the authenticated user’s password.
    verifyCurrentPassword(authUserId, currentPass);

    // get the auth user
    ApplicationUserEntity user =
        userRepo
            .findById(authUserId)
            .orElseThrow(() -> new IllegalStateException("Authenticated account was not found"));

    // get current time
    Instant now = Instant.now();

    // check if the current iser has an existing totp or not
    var existingFactor = totpFactorRepo.findById(authUserId);

    // if user has a totp
    if (existingFactor.isPresent()) {

      // get the totp
      TotpFactorEntity factor = existingFactor.get();

      // if the totp was already activated then throw error
      if (factor.getStatus() == TotpFactorStatus.ACTIVE) {
        throw new TotpAlreadyEnabledException("The TOTP is already active.");
      }

      // if totp was already issued and waiting to be activated throw error
      if (now.isBefore(factor.getPendingExpiresAt())) {
        throw new TotpEnrollmentAlreadyPendingException("the TOTP is already pending.");
      }

      // Remove expired pending setup before inserting a new row with the same user_id.
      totpFactorRepo.delete(factor);
      totpFactorRepo.flush();
    }

    // Generate a TOTP secret with TotpCodeService.
    String secret = totpCodeService.generateSecret();

    // Encrypt it with TotpSecretProtector.
    byte[] ciphertext = totpSecretProtector.encrypt(secret);

    // Save a PENDING factor with an expiry 10 minutes from now.
    Instant expiresAt = now.plus(Duration.ofMinutes(DURATION_MINUTES));

    // save the totp
    totpFactorRepo.save(new TotpFactorEntity(user, ciphertext, expiresAt));

    // create the uri using the account label which is the canonical email and the secret
    String provisioningUri =
        totpCodeService.createProvisioningUri(user.getCanonicalEmail(), secret);

    // Return the provisioning URI and expiry for the setup screen.
    return new EnrollmentSetup(provisioningUri, expiresAt);
  }

  @Transactional
  public void confirmEnrollment(UUID authenticatedUserId, String code) {

    // get the totp of auth factor and if not found throw error
    TotpFactorEntity factor =
        totpFactorRepo
            .findById(authenticatedUserId)
            .orElseThrow(TotpEnrollmentNotFoundException::new);

    // get the current tme
    Instant now = Instant.now();

    // if status of totp was active then throw error
    if (factor.getStatus() != TotpFactorStatus.PENDING) {
      throw new TotpAlreadyEnabledException("TOTP enrollment is not pending.");
    }

    // if time of activating was after the expiration time throw an error
    if (!now.isBefore(factor.getPendingExpiresAt())) {
      throw new TotpEnrollmentExpiredException("the TOTP is expired.");
    }

    // GET THE STORED secret and decrypt it
    String secret = totpSecretProtector.decrypt(factor.getEncryptedSecretCypherText());

    // if the code doesn't match the secret throw error
    if (!totpCodeService.isValidCode(secret, code)) {
      throw new InvalidTotpCodeException("the TOTP is invalid.");
    }

    // Changes PENDING to ACTIVE, sets activatedAt, and clears pendingExpiresAt.
    factor.activate(now);
  }

  private void verifyCurrentPassword(UUID userId, String currentPassword) {

    PasswordCredentialEntity credential =
        passwordRepo.findByUserId(userId).orElseThrow(InvalidCredentialException::new);

    if (!passwordEncoder.matches(currentPassword, credential.getPasswordHash())) {
      throw new InvalidCredentialException();
    }
  }
}
