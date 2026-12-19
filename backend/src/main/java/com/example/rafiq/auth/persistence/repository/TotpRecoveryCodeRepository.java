package com.example.rafiq.auth.persistence.repository;

import com.example.rafiq.auth.persistence.entity.TotpRecoveryCodeEntity;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TotpRecoveryCodeRepository extends JpaRepository<TotpRecoveryCodeEntity, UUID> {

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
      """
      update TotpRecoveryCodeEntity recoveryCode
         set recoveryCode.usedAt = :usedAt
       where recoveryCode.userId = :userId
         and recoveryCode.codeHash = :codeHash
         and recoveryCode.usedAt is null
      """)
  // The method returns 1 if it consumed the code, or 0 if the code doesn’t match or was already
  // used
  int markUsedIfUnused(
      @Param("userId") UUID userId,
      @Param("codeHash") byte[] codeHash,
      @Param("usedAt") Instant usedAt);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
      """
      delete from TotpRecoveryCodeEntity recoveryCode
       where recoveryCode.userId = :userId
      """)
  int deleteAllForUser(@Param("userId") UUID userId);

  boolean existsByUserId(UUID userId);
}
