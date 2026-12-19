package com.example.rafiq.auth.service.mfa.totp;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AesGcmTotpSecretProtectorTest {

  private static final String SECRET = "BASE32-TEST-SECRET";

  private AesGcmTotpSecretProtector protector;

  @BeforeEach
  void setUp() {
    SecretKey key = new SecretKeySpec(new byte[32], "AES");
    protector = new AesGcmTotpSecretProtector(key);
  }

  @Test
  void encryptsAndDecryptsSecret() {
    byte[] ciphertext = protector.encrypt(SECRET);

    assertNotEquals(
        SECRET,
        new String(ciphertext, StandardCharsets.UTF_8),
        "The database value must not contain the plaintext secret");
    assertTrue(ciphertext.length > SECRET.length());
    assertTrue(ciphertext[0] == 1, "Ciphertext should include the supported format version");
    assertArrayEquals(
        SECRET.getBytes(StandardCharsets.UTF_8),
        protector.decrypt(ciphertext).getBytes(StandardCharsets.UTF_8));
  }

  @Test
  void usesFreshIvForEachEncryption() {
    byte[] first = protector.encrypt(SECRET);
    byte[] second = protector.encrypt(SECRET);

    assertNotEquals(java.util.Arrays.toString(first), java.util.Arrays.toString(second));
    assertFalse(
        java.util.Arrays.equals(
            java.util.Arrays.copyOfRange(first, 1, 13),
            java.util.Arrays.copyOfRange(second, 1, 13)),
        "Each encryption must use a fresh IV");
  }

  @Test
  void rejectsUnsupportedCiphertextFormatVersion() {
    byte[] ciphertext = protector.encrypt(SECRET);
    ciphertext[0] = 2;

    assertThrows(IllegalArgumentException.class, () -> protector.decrypt(ciphertext));
  }

  @Test
  void rejectsTamperedCiphertext() {
    byte[] ciphertext = protector.encrypt(SECRET);
    ciphertext[ciphertext.length - 1] ^= 1;

    assertThrows(IllegalStateException.class, () -> protector.decrypt(ciphertext));
  }
}
