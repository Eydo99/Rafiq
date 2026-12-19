package com.example.rafiq.auth.service.mfa.enrollment;

import com.example.rafiq.auth.api.response.EnrollmentSetup;
import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.entity.PasswordCredentialEntity;
import com.example.rafiq.auth.persistence.entity.RoleEntity;
import com.example.rafiq.auth.persistence.entity.TotpFactorEntity;
import com.example.rafiq.auth.persistence.model.TotpFactorStatus;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.PasswordCredentialRepository;
import com.example.rafiq.auth.persistence.repository.TotpFactorRepository;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.account.InvalidCredentialException;
import com.example.rafiq.auth.service.mfa.challenge.MfaLoginService;
import com.example.rafiq.auth.service.mfa.recovery.RecoveryCodeService;
import com.example.rafiq.auth.service.mfa.totp.InvalidTotpCodeException;
import com.example.rafiq.auth.service.mfa.totp.TotpCodeService;
import com.example.rafiq.auth.service.mfa.totp.TotpSecretProtector;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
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
  private final RecoveryCodeService recoveryService;
  private final TotpSecretProtector totpSecretProtector;
  private final MfaLoginService mfaLoginService;

  public TotpEnrollmentService(
      ApplicationUserRepository userRepo,
      PasswordCredentialRepository passwordRepo,
      TotpFactorRepository totpFactorRepo,
      PasswordEncoder passwordEncoder,
      TotpCodeService totpCodeService,
      TotpSecretProtector totpSecretProtector,
      RecoveryCodeService recoveryService,
      MfaLoginService mfaLoginService) {
    this.userRepo = userRepo;
    this.passwordRepo = passwordRepo;
    this.totpFactorRepo = totpFactorRepo;
    this.passwordEncoder = passwordEncoder;
    this.totpCodeService = totpCodeService;
    this.totpSecretProtector = totpSecretProtector;
    this.recoveryService = recoveryService;
    this.mfaLoginService = mfaLoginService;
  }

  @Transactional
  public EnrollmentSetup startEnrollment(UUID authUserId, String currentPass) {

    // Recheck the authenticated user’s password.
    verifyCurrentPassword(authUserId, currentPass);

    return createEnrollment(loadUser(authUserId));
  }

  // Starts enrollment after the browser presents a valid Google-backed admin challenge.
  @Transactional
  public EnrollmentSetup startGoogleAdminEnrollment(UUID userId) {

    // get the account
    var user = loadUser(userId);

    // check that it is admin
    if (user.getRoles().stream().map(RoleEntity::getRoleCode).noneMatch("ADMIN"::equals)) {
      throw new InvalidCredentialException();
    }
    return createEnrollment(user);
  }

  private ApplicationUserEntity loadUser(UUID userId) {
    // get the auth user
    return userRepo.findById(userId).orElseThrow(InvalidCredentialException::new);
  }

  private EnrollmentSetup createEnrollment(ApplicationUserEntity user) {
    UUID authUserId = user.getId();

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
  public List<String> confirmEnrollment(UUID authenticatedUserId, String code) {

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

    // return the recovery codes list after confirming
    return recoveryService.generateNewSet(authenticatedUserId);
  }

  @Transactional
  public MfaEnrollmentConfirmation confirmEnrollmentAndAuthenticate(
      UUID authenticatedUserId, String code) {

    // get recovery codes
    List<String> recoveryCodes = confirmEnrollment(authenticatedUserId, code);

    // Consume the just-confirmed TOTP step and load the account before completing login.
    AuthenticatedAccount account = mfaLoginService.verify(authenticatedUserId, code);

    return new MfaEnrollmentConfirmation(account, recoveryCodes);
  }

  @Transactional
  public EnrollmentSetup startReplacement(
      UUID userId, String currentPassword, String currentMfaCode) {

    // check password matches the saved one at database
    verifyCurrentPassword(userId, currentPassword);

    // get current time
    Instant now = Instant.now();

    // get the active totp factor of that user if found
    TotpFactorEntity factor =
        totpFactorRepo
            .findById(userId)
            .filter(existing -> existing.getStatus() == TotpFactorStatus.ACTIVE)
            .orElseThrow(TotpEnrollmentNotFoundException::new);

    // if a replacement was already issued for that factor we can't issue a new one
    Instant pendingExpiry = factor.getReplacementExpiresAt();
    if (pendingExpiry != null && now.isBefore(pendingExpiry)) {
      throw new TotpEnrollmentAlreadyPendingException("A TOTP replacement is already pending.");
    }

    // Prove possession of the existing authenticator or an unused recovery code.
    mfaLoginService.verify(userId, currentMfaCode);

    // Reload after MFA verification,which can clear the persistence context.
    factor = totpFactorRepo.findById(userId).orElseThrow(TotpEnrollmentNotFoundException::new);

    // get the user
    ApplicationUserEntity user =
        userRepo
            .findById(userId)
            .orElseThrow(() -> new IllegalStateException("Authenticated account was not found"));

    // generate the new secret and encrypt it
    String replacementSecret = totpCodeService.generateSecret();
    byte[] encryptedSecret = totpSecretProtector.encrypt(replacementSecret);
    Instant expiresAt = now.plus(Duration.ofMinutes(DURATION_MINUTES));

    // update those rows inside the totp factor row
    factor.beginReplacement(encryptedSecret, expiresAt, now);

    // generate the new URI for the authenticator app
    String provisioningUri =
        totpCodeService.createProvisioningUri(user.getCanonicalEmail(), replacementSecret);

    // return the URI and the expiry time
    return new EnrollmentSetup(provisioningUri, expiresAt);
  }

  @Transactional
  public List<String> confirmReplacement(UUID userId, String code) {

    // get the saved totp factor for that user
    TotpFactorEntity factor =
        totpFactorRepo
            .findById(userId)
            .filter(existing -> existing.getStatus() == TotpFactorStatus.ACTIVE)
            .orElseThrow(TotpEnrollmentNotFoundException::new);

    // get the current time and the replacement expiry time
    Instant now = Instant.now();
    Instant expiresAt = factor.getReplacementExpiresAt();

    // no replacement was issued at all
    if (expiresAt == null) throw new TotpReplacementNotPendingException();

    // Expiry time is due
    if (!now.isBefore(expiresAt))
      throw new TotpEnrollmentExpiredException("TOTP replacement has expired.");

    // decrypt the saved secret with totp factor
    String newSecret = totpSecretProtector.decrypt(factor.getReplacementSecretCipherText());

    // check that the code matches the current window
    var matchingStep = totpCodeService.findMatchingTimeStep(newSecret, code);
    if (matchingStep.isEmpty()) {
      throw new InvalidTotpCodeException("The TOTP code is invalid.");
    }

    // update the totp factor row with new code and activation time
    factor.confirmReplacement(now, matchingStep.getAsLong());

    // Invalidate old recovery codes and return a new set once.
    return recoveryService.generateNewSet(userId);
  }

  private void verifyCurrentPassword(UUID userId, String currentPassword) {

    PasswordCredentialEntity credential =
        passwordRepo.findByUserId(userId).orElseThrow(InvalidCredentialException::new);

    if (!passwordEncoder.matches(currentPassword, credential.getPasswordHash())) {
      throw new InvalidCredentialException();
    }
  }
}
