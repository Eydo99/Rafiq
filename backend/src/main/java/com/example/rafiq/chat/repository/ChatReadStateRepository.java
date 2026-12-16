package com.example.rafiq.chat.repository;

import com.example.rafiq.chat.persistence.ChatReadStateEntity;
import com.example.rafiq.chat.persistence.ChatReadStateId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ChatReadStateRepository extends JpaRepository<ChatReadStateEntity, ChatReadStateId> {

    Optional<ChatReadStateEntity> findByRoomIdAndUserId(UUID roomId, UUID userId);
}
