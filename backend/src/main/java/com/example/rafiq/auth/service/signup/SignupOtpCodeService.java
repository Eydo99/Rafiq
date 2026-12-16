package com.example.rafiq.auth.service.signup;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

// generate an email OTP and check whether a submitted code matches.
public class SignupOtpCodeService {

  static final Duration VALIDITY = Duration.ofMinutes(10);

  private static final String ALGORITHM = "HmacSHA256";
  private static final int KEY_BYTES = 32;
  private static final int CODE_SPACE = 1_000_000;
  private static final Pattern CODE_FORMAT = Pattern.compile("[0-9]{6}");

  private final SecureRandom random = new SecureRandom();
  private final SecretKeySpec key;

  // prepares the HMAC key
  public SignupOtpCodeService(byte[] secretKey) {

    if (Objects.requireNonNull(secretKey, "secretKey").length != KEY_BYTES) {
      throw new IllegalArgumentException("The signup OTP key must be 32 bytes");
    }

    // SecretKeySpec wraps those bytes as a key for HmacSHA256,which the service uses both when
    // issuing and checking codes.
    this.key = new SecretKeySpec(secretKey, ALGORITHM);
  }

  // generates the code and returns its verifier
  public IssuedCode issue(UUID pendingSignupId) {

    Objects.requireNonNull(pendingSignupId, "pendingSignupId");

    // choose randomly from 0 to 999999 and pad the number with 0's till it become 6 digits
    String code = String.format(Locale.ROOT, "%06d", random.nextInt(CODE_SPACE));

    return new IssuedCode(code, verifierFor(pendingSignupId, code));
  }

  // checks what the user typed
  public boolean matches(UUID pendingSignupId, String submittedCode, byte[] storedVerifier) {

    Objects.requireNonNull(pendingSignupId, "pendingSignupId");

    if (submittedCode == null
        || submittedCode.length() != 6
        || !CODE_FORMAT.matcher(submittedCode).matches()
        || storedVerifier == null) {
      return false;
    }

    // recalculate the verifier with the submitted code and compares the bytes using
    // MessageDigest.isEqual.
    return MessageDigest.isEqual(verifierFor(pendingSignupId, submittedCode), storedVerifier);
  }

  // ties the code to the signup
  private byte[] verifierFor(UUID pendingSignupId, String code) {

    try {

      // creates the HMAC calculator
      Mac mac = Mac.getInstance(ALGORITHM);

      // gives it the secret key.
      mac.init(key);

      // calculates the verifier from input shaped like <signup-id>:004217
      // Changing the signup ID changes the input, so the same code used for a different signup
      // produces a different verifier.
      return mac.doFinal((pendingSignupId + ":" + code).getBytes(StandardCharsets.UTF_8));
    } catch (GeneralSecurityException exception) {
      throw new IllegalStateException("Could not calculate signup OTP verifier", exception);
    }
  }
}
