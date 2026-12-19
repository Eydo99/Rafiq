package com.example.rafiq.chat.repository;

import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatRoomRepository extends JpaRepository<ChatRoomEntity, UUID> {

    List<ChatRoomEntity> findAllByClassIdOrderByCreatedAtAsc(UUID classId);
    
        // SELECT *
        // FROM chat_rooms
        // WHERE class_id = ?
        // ORDER BY created_at ASC;


    Optional<ChatRoomEntity> findByClassIdAndRoomTypeAndSubjectIdIsNull(
            UUID classId, ChatRoomType roomType);

        // SELECT *
        // FROM chat_rooms
        // WHERE class_id = ? AND room_type = ? AND subject_id IS NULL;
        // Limit 1 

    Optional<ChatRoomEntity> findByClassIdAndRoomTypeAndSubjectId(
            UUID classId, ChatRoomType roomType, UUID subjectId);

        // SELECT *
        // FROM chat_rooms
        // WHERE class_id = ? AND room_type = ? AND subject_id = ?;
        // Limit 1
}
