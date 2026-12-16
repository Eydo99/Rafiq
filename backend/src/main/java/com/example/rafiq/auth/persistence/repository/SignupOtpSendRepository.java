package com.example.rafiq.auth.persistence.repository;

import com.example.rafiq.auth.persistence.entity.SignupOtpSendEntity;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SignupOtpSendRepository extends JpaRepository<SignupOtpSendEntity, UUID> {

  Optional<SignupOtpSendEntity> findFirstByCanonicalEmailOrderBySentAtDesc(String canonicalEmail);

  long countByCanonicalEmailAndResendTrueAndSentAtAfter(String canonicalEmail, Instant cutoff);
}
