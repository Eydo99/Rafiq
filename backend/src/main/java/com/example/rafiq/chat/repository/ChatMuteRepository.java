package com.example.rafiq.chat.repository;

import com.example.rafiq.chat.persistence.ChatMuteEntity;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMuteRepository extends JpaRepository<ChatMuteEntity, UUID> {

  @Query(
      "SELECT m FROM ChatMuteEntity m WHERE m.classId = :classId AND m.userId = :userId"
          + " AND m.liftedAt IS NULL AND (m.expiresAt IS NULL OR m.expiresAt > :now)")
  Optional<ChatMuteEntity> findActiveMute(
      @Param("classId") UUID classId, @Param("userId") UUID userId, @Param("now") Instant now);
}
