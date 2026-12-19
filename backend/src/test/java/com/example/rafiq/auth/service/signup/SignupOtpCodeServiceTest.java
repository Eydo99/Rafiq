package com.example.rafiq.auth.service.signup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class SignupOtpCodeServiceTest {

  private static final UUID SIGNUP_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
  private static final UUID OTHER_SIGNUP_ID =
      UUID.fromString("00000000-0000-0000-0000-000000000002");

  private final SignupOtpCodeService service = new SignupOtpCodeService(new byte[32]);

  @Test
  void issuesSixAsciiDigitsAndA32ByteVerifier() {
    IssuedCode issued = service.issue(SIGNUP_ID);

    assertTrue(issued.code().matches("[0-9]{6}"));
    assertEquals(32, issued.verifier().length);
  }

  @Test
  void acceptsIssuedCodeForItsOwnSignup() {
    IssuedCode issued = service.issue(SIGNUP_ID);

    assertTrue(service.matches(SIGNUP_ID, issued.code(), issued.verifier()));
  }

  @Test
  void rejectsDifferentCodeAndDifferentSignupId() {
    IssuedCode issued = service.issue(SIGNUP_ID);
    String replacementDigit = issued.code().startsWith("0") ? "1" : "0";
    String differentCode = replacementDigit + issued.code().substring(1);

    assertFalse(service.matches(SIGNUP_ID, differentCode, issued.verifier()));
    assertFalse(service.matches(OTHER_SIGNUP_ID, issued.code(), issued.verifier()));
  }

  @Test
  void rejectsMalformedCodesAndMissingVerifier() {
    IssuedCode issued = service.issue(SIGNUP_ID);

    assertFalse(service.matches(SIGNUP_ID, null, issued.verifier()));
    assertFalse(service.matches(SIGNUP_ID, "12345", issued.verifier()));
    assertFalse(service.matches(SIGNUP_ID, "1234567", issued.verifier()));
    assertFalse(service.matches(SIGNUP_ID, "12345a", issued.verifier()));
    assertFalse(service.matches(SIGNUP_ID, "１２３４５６", issued.verifier()));
    assertFalse(service.matches(SIGNUP_ID, issued.code(), null));
  }
}
