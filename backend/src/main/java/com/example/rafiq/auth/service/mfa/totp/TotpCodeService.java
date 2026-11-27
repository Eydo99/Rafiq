package com.example.rafiq.auth.service.mfa.totp;

import dev.samstevens.totp.code.CodeGenerator;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.exceptions.CodeGenerationException;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.secret.SecretGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import dev.samstevens.totp.time.TimeProvider;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Objects;
import java.util.OptionalLong;
import org.springframework.stereotype.Component;

/*
It creates setup information and checks codes. It does not manage the enrollment flow, encrypt or save secrets,
or create login sessions;
 */
@Component
public class TotpCodeService {

  private static final int TIMER_PERIOD_SECONDS = 30;
  private static final int SECRET_LENGTH = 32;
  private static final int ALLOWED_TIME_STEP_DISCREPANCY = 1;

  // creates a tool that generates a new secret for an authenticator app.
  private final SecretGenerator secretGenerator = new DefaultSecretGenerator(SECRET_LENGTH);

  // Generates codes for one specific TOTP time step and supplies the current epoch time.
  private final CodeGenerator codeGenerator;
  private final TimeProvider timeProvider;

  public TotpCodeService() {
    this.codeGenerator = new DefaultCodeGenerator(HashingAlgorithm.SHA1);
    this.timeProvider = new SystemTimeProvider();
  }

  // Package-private constructor lets tests control time and generate deterministic TOTP codes.
  TotpCodeService(CodeGenerator codeGenerator, TimeProvider timeProvider) {
    this.codeGenerator = Objects.requireNonNull(codeGenerator);
    this.timeProvider = Objects.requireNonNull(timeProvider);
  }

  // makes the secret that the app and Rafiq will share.Later, the enrollment service must encrypt
  // it before saving it.
  public String generateSecret() {
    return secretGenerator.generate();
  }

  /*
  packages the secret and TOTP settings into a otpauth:// URI that an authenticator app understands.
  The URI contains the secret, so return it only during pending setup and never log it.
  This method creates the URI; it doesn’t create a QR image. The frontend can turn the URI into a QR code
   */
  public String createProvisioningUri(String accountLabel, String secret) {
    return new QrData.Builder()
        .label(accountLabel)
        .secret(secret)
        .issuer("Rafiq")
        .algorithm(HashingAlgorithm.SHA1)
        .digits(6)
        .period(TIMER_PERIOD_SECONDS)
        .build()
        .getUri();
  }

  /*
  This first rejects a missing or incorrectly formatted code,
  then asks the library to check the six digits against the secret and time window
   */
  public boolean isValidCode(String secret, String code) {
    return findMatchingTimeStep(secret, code).isPresent();
  }

  /*
   * Returns the TOTP time step that generated the code, including the adjacent steps allowed for
   * small clock skew. When the code happens to match more than one step, returns the newest match.
   */
  public OptionalLong findMatchingTimeStep(String secret, String code) {

    // If the code is missing, malformed, or doesn’t match any of those counters, it returns
    // OptionalLong.empty()
    if (secret == null || code == null || !code.matches("\\d{6}")) {
      return OptionalLong.empty();
    }

    /*
    timeProvider.getTime() returns the current time in seconds. Dividing by the 30-second period converts that into
    a time-step number. For example, if the time is 300 seconds, the current step is 10.
     */
    long currentTimeStep = Math.floorDiv(timeProvider.getTime(), TIMER_PERIOD_SECONDS);

    // Long.MIN_VALUE is a sentinel meaning no candidate has matched yet. It can’t be confused with
    // a normal, nonnegative TOTP time step
    long matchingTimeStep = Long.MIN_VALUE;

    // This prepares the code for MessageDigest.isEqual(), which compares byte arrays in constant
    // time
    byte[] submittedCode = code.getBytes(StandardCharsets.US_ASCII);

    // Always check every allowed step, even after a match, to avoid leaking which step matched.
    // With the discrepancy set to 1, this loop checks offsets -1, 0, and 1: the previous, current,
    // and next time steps.
    for (int offset = -ALLOWED_TIME_STEP_DISCREPANCY;
        offset <= ALLOWED_TIME_STEP_DISCREPANCY;
        offset++) {

      // If the current step is 10, the candidates are 9, 10, and 11.
      long candidateTimeStep = currentTimeStep + offset;
      try {

        // The code generator uses the user’s secret and candidate step to calculate what the
        // authenticator code should be for that window
        byte[] expectedCode =
            codeGenerator.generate(secret, candidateTimeStep).getBytes(StandardCharsets.US_ASCII);

        /*
        If they match, the code records that step. It uses Math.max so that if the same six-digit value happens
        to match multiple candidate steps, it keeps the newest one
         */
        if (MessageDigest.isEqual(expectedCode, submittedCode)) {
          matchingTimeStep = Math.max(matchingTimeStep, candidateTimeStep);
        }
      } catch (CodeGenerationException exception) {
        // The library reports malformed or unusable secrets as code-generation failures.
        // Continue checking the other allowed steps, matching the prior verifier's behavior.
      }
    }

    // If nothing matched, it returns OptionalLong.empty(). Otherwise, it returns the matched step,
    // such as OptionalLong.of(10)
    return matchingTimeStep == Long.MIN_VALUE
        ? OptionalLong.empty()
        : OptionalLong.of(matchingTimeStep);
  }
}
