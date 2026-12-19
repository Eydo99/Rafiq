package com.example.rafiq.chat.service;

import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatRoomCacheService {

  private final ChatRoomRepository chatRoomRepository;

  public ChatRoomCacheService(ChatRoomRepository chatRoomRepository) {
    this.chatRoomRepository = chatRoomRepository;
  }

  @Cacheable(value = "chatRooms", key = "#classId", sync = true)
  @Transactional(readOnly = true)
  public List<ChatRoomEntity> getRoomsForClass(UUID classId) {
    return chatRoomRepository.findAllByClassIdOrderByCreatedAtAsc(classId).stream()
        .filter(room -> room.getRoomType() != ChatRoomType.SUBJECT)
        .toList();
  }

  @CacheEvict(value = "chatRooms", key = "#classId")
  public void evictClassRooms(UUID classId) {
    // Eviction handled by Spring Cache AOP proxy
  }
}
