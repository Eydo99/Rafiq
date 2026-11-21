package com.example.rafiq.auth.config;

import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TotpEncryptionConfig {

  @Bean
  SecretKey totpEncryptionKey(@Value("${rafiq.auth.totp.encryption-key}") String base64Key) {

    byte[] keyBytes;

    try {
      keyBytes = Base64.getDecoder().decode(base64Key);
    } catch (IllegalArgumentException exception) {
      throw new IllegalStateException("TOTP encryption key must be valid Base64", exception);
    }

    if (keyBytes.length != 32) {
      throw new IllegalStateException("TOTP encryption key must decode to exactly 32 bytes");
    }

    return new SecretKeySpec(keyBytes, "AES");
  }
}
