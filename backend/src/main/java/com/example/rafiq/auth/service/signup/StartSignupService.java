package com.example.rafiq.auth.service.signup;

import com.example.rafiq.auth.persistence.entity.PendingSignupEntity;
import com.example.rafiq.auth.persistence.entity.SignupOtpSendEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.PendingSignupRepository;
import com.example.rafiq.auth.persistence.repository.SignupOtpSendRepository;
import com.example.rafiq.auth.service.account.UsernameAlreadyTakenException;
import com.example.rafiq.auth.service.google.GoogleSignupClaim;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

public class StartSignupService {

  private final PendingSignupRepository pendingSignupRepo;
  private final SignupOtpSendRepository sends;
  private final ApplicationUserRepository userRepo;
  private final SignupOtpCodeService otpCodeService;
  private final PasswordEncoder passwordEncoder;
  private final Clock clock;

  public StartSignupService(
      PendingSignupRepository pendingSignupRepository,
      SignupOtpSendRepository sends,
      ApplicationUserRepository userRepository,
      SignupOtpCodeService otpCodeService,
      PasswordEncoder passwordEncoder,
      Clock clock) {
    this.pendingSignupRepo = pendingSignupRepository;
    this.sends = sends;
    this.userRepo = userRepository;
    this.otpCodeService = otpCodeService;
    this.passwordEncoder = passwordEncoder;
    this.clock = clock;
  }

  @Transactional
  Optional<IssuedCode> startNewSignup(
      String email, String username, String password, Optional<GoogleSignupClaim> googleClaim) {

    // prepare the signup data
    String originalEmail = email.trim();
    String canonicalEmail = originalEmail.toLowerCase(Locale.ROOT);

    // check Email already registered or Email already pending : Returns no new code and creates no
    // pending signup.
    if (pendingSignupRepo.findByCanonicalEmail(canonicalEmail).isPresent()
        || userRepo.existsByCanonicalEmail(canonicalEmail)) {
      return Optional.empty();
    }

    // check Username already taken
    if (userRepo.existsByUsername(username)) {
      throw new UsernameAlreadyTakenException();
    }

    String passwordHash = passwordEncoder.encode(password);

    // generate the id which will be pk of saved record ,but we need it early for the code verifier
    UUID signupId = UUID.randomUUID();

    // get the current time now
    Instant now = clock.instant();

    // generate the code and its verifier
    IssuedCode issued = otpCodeService.issue(signupId);

    // create the record
    PendingSignupEntity pending =
        new PendingSignupEntity(
            signupId,
            originalEmail,
            canonicalEmail,
            username,
            passwordHash,
            issued.verifier(),
            now.plus(SignupOtpCodeService.VALIDITY),
            now);

    // save the record into the db
    googleClaim
        .filter(claim -> claim.matches(canonicalEmail, now))
        .ifPresent(claim -> pending.attachGoogleClaim(claim.subject(), claim.expiresAt()));
    pendingSignupRepo.save(pending);
    sends.save(new SignupOtpSendEntity(canonicalEmail, now, false));

    // return the code and its verifier
    return Optional.of(issued);
  }
}
