package com.example.rafiq.auth.service.mfa.totp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.samstevens.totp.code.CodeGenerator;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.time.TimeProvider;
import java.util.OptionalLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TotpCodeServiceTest {

  private static final String SECRET = "JBSWY3DPEHPK3PXP";
  private static final long CURRENT_TIME_STEP = 1_000_000L;
  private static final int PERIOD_SECONDS = 30;

  private TotpCodeService totpCodeService;
  private CodeGenerator codeGenerator;

  @BeforeEach
  void setUp() {
    codeGenerator = new DefaultCodeGenerator(HashingAlgorithm.SHA1);
    TimeProvider fixedTimeProvider = () -> CURRENT_TIME_STEP * PERIOD_SECONDS;
    totpCodeService = new TotpCodeService(codeGenerator, fixedTimeProvider);
  }

  @Test
  void generatesThirtyTwoCharacterSecret() {
    String secret = totpCodeService.generateSecret();

    assertTrue(secret.matches("[A-Z2-7]{32}"));
  }

  @Test
  void createsProvisioningUriWithMatchingTotpSettings() {
    String uri = totpCodeService.createProvisioningUri("student@example.edu", "TESTSECRET12345678");

    assertTrue(uri.startsWith("otpauth://totp/"));
    assertTrue(uri.contains("secret=TESTSECRET12345678"));
    assertTrue(uri.contains("issuer=Rafiq"));
    assertTrue(uri.contains("algorithm=SHA1"));
    assertTrue(uri.contains("digits=6"));
    assertTrue(uri.contains("period=30"));
  }

  @Test
  void rejectsMissingOrMalformedCodes() {
    assertFalse(totpCodeService.isValidCode("TESTSECRET12345678", null));
    assertFalse(totpCodeService.isValidCode("TESTSECRET12345678", "12345"));
    assertFalse(totpCodeService.isValidCode("TESTSECRET12345678", "12ab56"));
  }

  @Test
  void returnsCurrentTimeStepWhenCurrentCodeMatches() throws Exception {
    String code = codeGenerator.generate(SECRET, CURRENT_TIME_STEP);

    OptionalLong matchingStep = totpCodeService.findMatchingTimeStep(SECRET, code);

    assertEquals(OptionalLong.of(CURRENT_TIME_STEP), matchingStep);
  }

  @Test
  void acceptsPreviousTimeStepWithinConfiguredClockTolerance() throws Exception {
    String code = codeGenerator.generate(SECRET, CURRENT_TIME_STEP - 1);

    OptionalLong matchingStep = totpCodeService.findMatchingTimeStep(SECRET, code);

    assertEquals(OptionalLong.of(CURRENT_TIME_STEP - 1), matchingStep);
  }

  @Test
  void acceptsNextTimeStepWithinConfiguredClockTolerance() throws Exception {
    String code = codeGenerator.generate(SECRET, CURRENT_TIME_STEP + 1);

    OptionalLong matchingStep = totpCodeService.findMatchingTimeStep(SECRET, code);

    assertEquals(OptionalLong.of(CURRENT_TIME_STEP + 1), matchingStep);
  }

  @Test
  void returnsEmptyWhenSixDigitCodeDoesNotMatchAnyAllowedStep() throws Exception {
    String codeFromDistantStep = codeGenerator.generate(SECRET, CURRENT_TIME_STEP + 10);

    OptionalLong matchingStep = totpCodeService.findMatchingTimeStep(SECRET, codeFromDistantStep);

    assertEquals(OptionalLong.empty(), matchingStep);
  }

  @Test
  void returnsEmptyForMalformedCode() {
    assertEquals(OptionalLong.empty(), totpCodeService.findMatchingTimeStep(SECRET, "12ab56"));
    assertEquals(OptionalLong.empty(), totpCodeService.findMatchingTimeStep(SECRET, null));
  }
}
