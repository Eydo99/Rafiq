package com.example.rafiq.chat.repository;

import com.example.rafiq.chat.enums.ChatMessageStatus;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, UUID> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select message from ChatMessageEntity message where message.id = :id")
  Optional<ChatMessageEntity> findByIdForUpdate(@Param("id") UUID id);

  List<ChatMessageEntity> findByRoomIdAndStatusAndPinnedAtIsNotNullOrderByPinnedAtDescIdDesc(
      UUID roomId, ChatMessageStatus status);

  List<ChatMessageEntity> findByRoomIdAndStatusOrderByCreatedAtDescIdDesc(
      UUID roomId, ChatMessageStatus status, Pageable pageable);

  List<ChatMessageEntity> findByRoomIdOrderByCreatedAtDescIdDesc(UUID roomId, Pageable pageable);

  // SELECT *
  // FROM chat_messages
  // WHERE room_id = ?
  // AND status = ?
  // ORDER BY created_at DESC, id DESC
  // LIMIT ? (50)
  // OFFSET ? (0);

  @Query(
      """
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

  @Query(
      """
      select message
      from ChatMessageEntity message
      where message.roomId = :roomId
        and (message.createdAt < :createdAt
             or (message.createdAt = :createdAt and message.id < :messageId))
      order by message.createdAt desc, message.id desc
      """)
  List<ChatMessageEntity> findEarlierMessagesByRoomId(
      @Param("roomId") UUID roomId,
      @Param("createdAt") Instant createdAt,
      @Param("messageId") UUID messageId,
      Pageable pageable);

  Optional<ChatMessageEntity> findByIdAndRoomId(UUID id, UUID roomId);

  Optional<ChatMessageEntity> findFirstByRoomIdAndStatusOrderByCreatedAtDescIdDesc(
      UUID roomId, ChatMessageStatus status);

  @Query(
      """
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

  @Query(
      """
      SELECT m FROM ChatMessageEntity m
      WHERE m.roomId = :roomId
        AND (m.createdAt > :afterCreatedAt
             OR (m.createdAt = :afterCreatedAt AND m.id > :afterId))
      ORDER BY m.createdAt ASC, m.id ASC
      """)
  List<ChatMessageEntity> findMessagesAfterByRoomId(
      @Param("roomId") UUID roomId,
      @Param("afterCreatedAt") Instant afterCreatedAt,
      @Param("afterId") UUID afterId,
      Pageable pageable);

  @Query(
      value =
          """
          SELECT room.id AS "roomId",
                 CAST(LEAST(COUNT(unread_message.id), 100) AS INTEGER) AS "unreadCount",
                 COALESCE(read_state.is_muted, FALSE) AS "muted"
          FROM chat_rooms room
          LEFT JOIN chat_read_state read_state
                 ON read_state.room_id = room.id
                AND read_state.user_id = :userId
          LEFT JOIN chat_messages last_read_message
                 ON last_read_message.id = read_state.last_read_message_id
                AND last_read_message.room_id = room.id
          LEFT JOIN chat_messages unread_message
                 ON unread_message.room_id = room.id
                AND unread_message.status = 'VISIBLE'
                AND unread_message.user_id <> :userId
                AND (
                    (read_state.last_read_message_id IS NOT NULL
                     AND (unread_message.created_at, unread_message.id)
                         > (last_read_message.created_at, last_read_message.id))
                    OR
                    (read_state.last_read_message_id IS NULL
                     AND unread_message.created_at > read_state.last_read_at)
                )
          WHERE room.class_id = :classId
          GROUP BY room.id, read_state.is_muted
          """,
      nativeQuery = true)
  List<ChatRoomUnreadCountProjection> findUnreadCountsByClassIdAndUserId(
      @Param("classId") UUID classId, @Param("userId") UUID userId);

  @Query(
      value =
          """
          SELECT DISTINCT ON (m.room_id)
                 m.room_id AS "roomId",
                 m.id AS "messageId",
                 m.body AS "content",
                 m.user_id AS "senderId",
                 COALESCE(u.username, 'Unknown User') AS "senderUsername",
                 m.created_at AS "createdAt",
                 (m.status <> 'VISIBLE' OR m.deleted_at IS NOT NULL) AS "deleted",
                 (m.attached_item_id IS NOT NULL) AS "hasAttachment"
          FROM chat_messages m
          LEFT JOIN app_user u ON u.id = m.user_id
          WHERE m.room_id IN (:roomIds)
          ORDER BY m.room_id, m.created_at DESC, m.id DESC
          """,
      nativeQuery = true)
  List<ChatRoomLastMessageProjection> findLatestMessagesByRoomIds(
      @Param("roomIds") Collection<UUID> roomIds);
}
