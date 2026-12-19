package com.example.rafiq.auth.service.mfa.recovery;

import com.example.rafiq.auth.persistence.entity.TotpRecoveryCodeEntity;
import com.example.rafiq.auth.persistence.repository.TotpRecoveryCodeRepository;
import jakarta.transaction.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/*
creates a fresh set of recovery codes for one user.
It saves only hashes in the database and returns the original codes
so the application can show them to the user once
 */
@Service
public class RecoveryCodeService {

  // number of recovery codes
  private static final int CODE_COUNT = 10;

  // each code starts with 16 random bytes
  private static final int RANDOM_BYTES = 16;

  private final TotpRecoveryCodeRepository recoveryCodeRepository;
  private final SecureRandom secureRandom = new SecureRandom();

  public RecoveryCodeService(TotpRecoveryCodeRepository recoveryCodeRepository) {
    this.recoveryCodeRepository = recoveryCodeRepository;
  }

  @Transactional
  public List<String> generateNewSet(UUID userId) {

    // deletes any previous recovery-code set, so old codes stop working when a replacement set is
    // generated.
    recoveryCodeRepository.deleteAllForUser(userId);

    // holds the original codes, for the one-time response
    List<String> plaintextCodes = new ArrayList<>(CODE_COUNT);

    // holds database objects containing the hashes.
    List<TotpRecoveryCodeEntity> entities = new ArrayList<>(CODE_COUNT);

    for (int i = 0; i < CODE_COUNT; i++) {

      // For each code, it creates a new 16-byte array and fills it with secure random data
      byte[] randomBytes = new byte[RANDOM_BYTES];
      secureRandom.nextBytes(randomBytes);

      // converts the random bytes into a printable string using URL-safe Base64
      String code = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

      // original code goes into the response list
      plaintextCodes.add(code);

      // Its SHA-256 hash goes into a database entity
      entities.add(new TotpRecoveryCodeEntity(userId, sha256(code)));
    }

    // saves all the hash records
    recoveryCodeRepository.saveAll(entities);

    // return an unmodifiable list of the original codes
    return List.copyOf(plaintextCodes);
  }

  /*
  validate the submitted code’s format, hash it, and ask the repository to mark that matching code used.
  The repository’s conditional update handles simultaneous attempts safely.
   */
  @Transactional
  public boolean verifyAndConsume(UUID userId, String submittedCode) {
    if (submittedCode == null || !submittedCode.matches("[A-Za-z0-9_-]{22}")) {
      return false;
    }

    byte[] codeHash = sha256(submittedCode);
    return recoveryCodeRepository.markUsedIfUnused(userId, codeHash, Instant.now()) == 1;
  }

  // convert the printable code to bytes and computes its SHA-256 hash
  private byte[] sha256(String code) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.US_ASCII));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is unavailable", exception);
    }
  }
}
