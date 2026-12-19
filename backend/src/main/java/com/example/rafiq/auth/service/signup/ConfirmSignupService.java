package com.example.rafiq.auth.service.signup;

import com.example.rafiq.auth.persistence.DatabaseConstraints;
import com.example.rafiq.auth.persistence.entity.AccountProviderIdentityEntity;
import com.example.rafiq.auth.persistence.entity.PendingSignupEntity;
import com.example.rafiq.auth.persistence.repository.AccountProviderIdentityRepository;
import com.example.rafiq.auth.persistence.repository.PendingSignupRepository;
import com.example.rafiq.auth.service.account.SignupAccountWriter;
import com.example.rafiq.auth.service.account.UsernameAlreadyTakenException;
import com.example.rafiq.auth.service.google.GoogleIdentityAlreadyLinkedException;
import com.example.rafiq.auth.service.google.GoogleSignupFlow;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

public class ConfirmSignupService {

  private final PendingSignupRepository pendingSignupRepo;
  private final SignupOtpCodeService otpCodeService;
  private final SignupAccountWriter accountWriter;
  private final AccountProviderIdentityRepository providerIdentities;
  private final Clock clock;

  public ConfirmSignupService(
      PendingSignupRepository pendingSignups,
      SignupOtpCodeService otpCodes,
      SignupAccountWriter accountWriter,
      AccountProviderIdentityRepository providerIdentities,
      Clock clock) {
    this.pendingSignupRepo = pendingSignups;
    this.otpCodeService = otpCodes;
    this.accountWriter = accountWriter;
    this.providerIdentities = providerIdentities;
    this.clock = clock;
  }

  @Transactional
  public boolean confirm(String email, String submittedCode) {

    // get the canonical email that will be used for lookup
    String canonicalEmail = email.trim().toLowerCase(Locale.ROOT);

    // get the pending signup request for that email using the lock lookup so two requests can’t
    // consume the same code.
    PendingSignupEntity pending =
        pendingSignupRepo.findForUpdateByCanonicalEmail(canonicalEmail).orElse(null);

    // Checks the expiry and failed-attempt count.
    Instant now = clock.instant();
    if (pending == null
        || !now.isBefore(pending.getOtpExpiresAt())
        || !pending.hasAttemptsRemaining()) {
      return false;
    }

    // A wrong code increments the count, and that increment must commit even though verification
    // failed.
    if (!otpCodeService.matches(pending.getId(), submittedCode, pending.getOtpVerifier())) {
      // Returning normally lets the transaction commit the failed attempt.
      pending.recordFailedAttempt();
      return false;
    }

    // On a correct code,creates the user,stores the existing password hash from the pending
    // row,assigns STUDENT
    try {

      // create the Student account using the password hash already stored on the pending signup.
      var user =
          accountWriter.createWithPasswordHash(
              pending.getOriginalEmail(),
              pending.getCanonicalEmail(),
              pending.getPasswordHash(),
              pending.getUsername());

      // return the Google subject only if the pending row has a claim that is still valid.
      String googleSubject = pending.activeGoogleSubject(now);

      // If the claim has expired, the valid OTP still completes ordinary email signup.
      if (googleSubject != null) {
        providerIdentities.saveAndFlush(
            new AccountProviderIdentityEntity(user, GoogleSignupFlow.PROVIDER, googleSubject));
      }
    } catch (DataIntegrityViolationException exception) {
      String constraint = DatabaseConstraints.nameOf(exception);
      if ("unique_user_username".equals(constraint)) {
        throw new UsernameAlreadyTakenException();
      }
      if ("unique_account_provider_identity".equals(constraint)) {
        throw new GoogleIdentityAlreadyLinkedException();
      }
      throw exception;
    }

    // delete the pending signup in one transaction.
    pendingSignupRepo.delete(pending);

    return true;
  }
}
