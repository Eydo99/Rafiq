package com.example.rafiq.auth.persistence.repository;

import com.example.rafiq.auth.persistence.entity.PendingSignupEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface PendingSignupRepository extends JpaRepository<PendingSignupEntity, UUID> {

  Optional<PendingSignupEntity> findByCanonicalEmail(String canonicalEmail);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<PendingSignupEntity> findForUpdateByCanonicalEmail(String canonicalEmail);
}
