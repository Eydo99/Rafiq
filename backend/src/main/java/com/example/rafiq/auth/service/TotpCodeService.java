package com.example.rafiq.auth.service;

import dev.samstevens.totp.code.CodeGenerator;
import dev.samstevens.totp.code.CodeVerifier;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.DefaultCodeVerifier;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.secret.SecretGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import org.springframework.stereotype.Component;

/*
It creates setup information and checks codes. It does not manage the enrollment flow, encrypt or save secrets,
or create login sessions;
 */
@Component
public class TotpCodeService {

  private static final int TIMER_PERIOD_SECONDS = 30;
  private static final int SECRET_LENGTH = 32;

  // creates a tool that generates a new secret for an authenticator app.
  private final SecretGenerator secretGenerator = new DefaultSecretGenerator(SECRET_LENGTH);

  // checks whether a code matches a secret and the current time.
  private final CodeVerifier codeVerifier;

  public TotpCodeService() {
    /*
    configures how TOTP codes are calculated. SHA-1 here is the HMAC algorithm used by common authenticator apps,
    so it needs to match the algorithm included in the setup URI.
     */
    CodeGenerator codeGenerator = new DefaultCodeGenerator(HashingAlgorithm.SHA1);

    /*
    The verifier uses the server’s system clock and expects codes to change every 30 seconds.
    A discrepancy of 1 accepts a code from the current time step or one adjacent step to
    allow for small clock differences
     */
    DefaultCodeVerifier verifier = new DefaultCodeVerifier(codeGenerator, new SystemTimeProvider());

    verifier.setTimePeriod(TIMER_PERIOD_SECONDS);
    verifier.setAllowedTimePeriodDiscrepancy(1);

    this.codeVerifier = verifier;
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
    return code != null && code.matches("\\d{6}") && codeVerifier.isValidCode(secret, code);
  }
}
