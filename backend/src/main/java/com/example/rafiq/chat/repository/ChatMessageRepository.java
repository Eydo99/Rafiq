package com.example.rafiq.chat.repository;

import com.example.rafiq.chat.enums.ChatMessageStatus;
import com.example.rafiq.chat.persistence.ChatMessageEntity;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, UUID> {

    List<ChatMessageEntity> findByRoomIdAndStatusOrderByCreatedAtDescIdDesc(
            UUID roomId, ChatMessageStatus status, Pageable pageable);

        // SELECT *
        // FROM chat_messages
        // WHERE room_id = ?
        // AND status = ?
        // ORDER BY created_at DESC, id DESC
        // LIMIT ? (50)
        // OFFSET ? (0);




    @Query("""
            select message
            from ChatMessageEntity message
            where message.roomId = :roomId
              and message.status = :status
              and (message.createdAt < :createdAt
                   or (message.createdAt = :createdAt and message.id < :messageId))
            order by message.createdAt desc, message.id desc
            """)

    List<ChatMessageEntity> findEarlierMessages(
            @Param("roomId") UUID roomId,
            @Param("status") ChatMessageStatus status,
            @Param("createdAt") Instant createdAt,
            @Param("messageId") UUID messageId,
            Pageable pageable);

    Optional<ChatMessageEntity> findByIdAndRoomId(UUID id, UUID roomId);

    @Query("""
            SELECT m FROM ChatMessageEntity m
            WHERE m.roomId = :roomId
              AND m.status = com.example.rafiq.chat.enums.ChatMessageStatus.VISIBLE
              AND (m.createdAt > :afterCreatedAt
                   OR (m.createdAt = :afterCreatedAt AND m.id > :afterId))
            ORDER BY m.createdAt ASC, m.id ASC
            """)
    List<ChatMessageEntity> findVisibleMessagesAfter(
            @Param("roomId") UUID roomId,
            @Param("afterCreatedAt") Instant afterCreatedAt,
            @Param("afterId") UUID afterId,
            Pageable pageable);
}
