package com.example.rafiq.chat.repository;

import com.example.rafiq.chat.persistence.ChatReadStateEntity;
import com.example.rafiq.chat.persistence.ChatReadStateId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatReadStateRepository
    extends JpaRepository<ChatReadStateEntity, ChatReadStateId> {

  Optional<ChatReadStateEntity> findByRoomIdAndUserId(UUID roomId, UUID userId);

  @Modifying(flushAutomatically = true)
  @Query(
      value =
          """
          INSERT INTO chat_read_state (room_id, user_id, last_read_message_id, last_read_at, is_muted)
          VALUES (
              :roomId,
              :userId,
              (
                  SELECT message.id
                  FROM chat_messages message
                  WHERE message.room_id = :roomId
                    AND message.status = 'VISIBLE'
                  ORDER BY message.created_at DESC, message.id DESC
                  LIMIT 1
              ),
              CURRENT_TIMESTAMP,
              false
          )
          ON CONFLICT (room_id, user_id) DO NOTHING
          """,
      nativeQuery = true)
  int initializeIfAbsent(@Param("roomId") UUID roomId, @Param("userId") UUID userId);
}
