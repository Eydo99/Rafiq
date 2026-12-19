package com.example.rafiq.auth.service.mfa.totp;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Objects;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.springframework.stereotype.Component;

@Component
public class AesGcmTotpSecretProtector implements TotpSecretProtector {

  // selects authenticated encryption. GCM both encrypts the secret and detects if the stored
  // ciphertext has been changed
  private static final String TRANSFORMATION = "AES/GCM/NoPadding";

  // marks which format produced the stored bytes, so future code can recognize older formats.
  private static final byte FORMAT_VERSION = 1;

  // sets the length of a fresh random value used for each encryption.The IV isn’t secret; it must
  // be stored with the ciphertext
  private static final int IV_LENGTH = 12;

  // sets the integrity tag size.
  private static final int TAG_LENGTH_BITS = 128;

  // configured at totpEncryptionConfig and injectable through the bean
  private final SecretKey encryptionKey;

  private final SecureRandom secureRandom = new SecureRandom();

  public AesGcmTotpSecretProtector(SecretKey encryptionKey) {
    this.encryptionKey = Objects.requireNonNull(encryptionKey);
  }

  @Override
  public byte[] encrypt(String secret) {
    Objects.requireNonNull(secret);

    try {
      byte[] iv = new byte[IV_LENGTH];

      // creates a new IV.
      secureRandom.nextBytes(iv);

      // The method initializes AES-GCM with the injected key and IV.
      Cipher cipher = Cipher.getInstance(TRANSFORMATION);
      cipher.init(Cipher.ENCRYPT_MODE, encryptionKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv));

      // encrypts the secret and generates the integrity tag
      byte[] encrypted = cipher.doFinal(secret.getBytes(StandardCharsets.UTF_8));

      // packs the version, IV, and encrypted data into one byte array for PostgreSQL.
      return ByteBuffer.allocate(1 + IV_LENGTH + encrypted.length)
          .put(FORMAT_VERSION)
          .put(iv)
          .put(encrypted)
          .array();
    } catch (GeneralSecurityException exception) {
      throw new IllegalStateException("Could not encrypt TOTP secret", exception);
    }
  }

  @Override
  public String decrypt(byte[] ciphertext) {
    Objects.requireNonNull(ciphertext);

    try {

      // It reads the version and IV back out of the byte array
      ByteBuffer buffer = ByteBuffer.wrap(ciphertext);

      if (buffer.get() != FORMAT_VERSION) {
        throw new IllegalArgumentException("Unsupported ciphertext format");
      }

      byte[] iv = new byte[IV_LENGTH];
      buffer.get(iv);

      byte[] encrypted = new byte[buffer.remaining()];
      buffer.get(encrypted);

      // initializes AES-GCM with the same key and IV
      Cipher cipher = Cipher.getInstance(TRANSFORMATION);
      cipher.init(Cipher.DECRYPT_MODE, encryptionKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv));

      /*
      GCM verifies the integrity tag during decryption. If the ciphertext or tag was altered,
       decryption fails rather than returning a potentially corrupted secret.
       */
      return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    } catch (GeneralSecurityException exception) {
      throw new IllegalStateException("Could not decrypt TOTP secret", exception);
    }
  }
}
