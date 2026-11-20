package com.example.rafiq.auth.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TotpCodeServiceTest {

  private TotpCodeService totpCodeService;

  @BeforeEach
  void setUp() {
    totpCodeService = new TotpCodeService();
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
}
