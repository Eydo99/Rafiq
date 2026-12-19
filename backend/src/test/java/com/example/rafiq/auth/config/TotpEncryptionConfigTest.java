package com.example.rafiq.auth.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Base64;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;

class TotpEncryptionConfigTest {

  private final TotpEncryptionConfig configuration = new TotpEncryptionConfig();

  @Test
  void createsAesKeyFromThirtyTwoBase64DecodedBytes() {
    String encodedKey = Base64.getEncoder().encodeToString(new byte[32]);

    SecretKey key = configuration.totpEncryptionKey(encodedKey);

    assertEquals("AES", key.getAlgorithm());
    assertEquals(32, key.getEncoded().length);
  }

  @Test
  void rejectsMalformedBase64Key() {
    assertThrows(IllegalStateException.class, () -> configuration.totpEncryptionKey("not-base64!"));
  }

  @Test
  void rejectsKeyWithWrongDecodedLength() {
    String encodedShortKey = Base64.getEncoder().encodeToString(new byte[16]);

    assertThrows(
        IllegalStateException.class, () -> configuration.totpEncryptionKey(encodedShortKey));
  }
}
