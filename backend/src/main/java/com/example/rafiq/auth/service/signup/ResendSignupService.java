package com.example.rafiq.auth.service.signup;

import com.example.rafiq.auth.persistence.entity.PendingSignupEntity;
import com.example.rafiq.auth.persistence.entity.SignupOtpSendEntity;
import com.example.rafiq.auth.persistence.repository.PendingSignupRepository;
import com.example.rafiq.auth.persistence.repository.SignupOtpSendRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

// decides whether a pending signup can get another OTP. If it can, the service replaces the old
// code
// and records the resend in one database transaction.
public class ResendSignupService {

  private static final Duration COOLDOWN = Duration.ofSeconds(60);
  private static final Duration RESEND_WINDOW = Duration.ofHours(1);
  private static final int MAX_RESENDS = 5;

  private final PendingSignupRepository pendingSignups;
  private final SignupOtpSendRepository sends;
  private final SignupOtpCodeService otpCodes;
  private final Clock clock;

  public ResendSignupService(
      PendingSignupRepository pendingSignups,
      SignupOtpSendRepository sends,
      SignupOtpCodeService otpCodes,
      Clock clock) {
    this.pendingSignups = pendingSignups;
    this.sends = sends;
    this.otpCodes = otpCodes;
    this.clock = clock;
  }

  @Transactional
  Optional<Replacement> issueReplacement(String email) {

    // get the canonical email
    String canonicalEmail = email.trim().toLowerCase(Locale.ROOT);

    // lock the pending row until the transaction ends
    // If two resend requests arrive together,the second waits while the first updates the OTP and
    // records the send
    PendingSignupEntity pending =
        pendingSignups.findForUpdateByCanonicalEmail(canonicalEmail).orElse(null);

    // this account never issued an otp before then no replacement is issed to it
    if (pending == null) {
      return Optional.empty();
    }

    // get the current time
    Instant now = clock.instant();

    // check the latest otp resend time if none found return the creation time
    Instant lastSend =
        sends
            .findFirstByCanonicalEmailOrderBySentAtDesc(canonicalEmail)
            .map(SignupOtpSendEntity::getSentAt)
            .orElse(pending.getCreatedAt());

    // if the cooldown hasn't passed yet or you passed the max resends then no replacement can be
    // issued for you
    if (now.isBefore(lastSend.plus(COOLDOWN))
        || sends.countByCanonicalEmailAndResendTrueAndSentAtAfter(
                canonicalEmail, now.minus(RESEND_WINDOW))
            >= MAX_RESENDS) {
      return Optional.empty();
    }

    // get the previous code verifier
    byte[] previousVerifier = pending.getOtpVerifier();

    IssuedCode issued;

    // A randomly generated six-digit code can repeat.
    // For the same signup ID, the same code produces the same verifier,
    // so the loop regenerates if it draws the current code again
    do {
      issued = otpCodes.issue(pending.getId());
    } while (Arrays.equals(previousVerifier, issued.verifier()));

    // stores the new verifier,sets the expiry to ten minutes from now and resets failed attempts to
    // zero.
    pending.replaceOtp(issued.verifier(), now.plus(SignupOtpCodeService.VALIDITY));

    // JPA tracks the change to the locked entity and commits it together with the new send-history
    // row.
    sends.save(new SignupOtpSendEntity(canonicalEmail, now, true));

    // carry the plaintext code and the stored email address back to the delivery service
    return Optional.of(new Replacement(pending.getOriginalEmail(), issued.code()));
  }
}
