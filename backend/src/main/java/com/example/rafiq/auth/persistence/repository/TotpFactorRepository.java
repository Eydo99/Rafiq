package com.example.rafiq.auth.persistence.repository;

import com.example.rafiq.auth.persistence.entity.TotpFactorEntity;
import com.example.rafiq.auth.persistence.model.TotpFactorStatus;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TotpFactorRepository extends JpaRepository<TotpFactorEntity, UUID> {

  /*
  The returned row count tells the login service what happened:
  - 1: this step was new and has now been consumed.
  - 0: the step was already used, or the factor isn’t active; reject the code.
   */
  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
      """
      update TotpFactorEntity factor
         set factor.lastUsedStep = :step
       where factor.userId = :userId
         and factor.status = :status
         and (factor.lastUsedStep is null or factor.lastUsedStep < :step)
      """)
  int markStepUsedIfNewer(
      @Param("userId") UUID userId,
      @Param("step") long step,
      @Param("status") TotpFactorStatus status);
}
