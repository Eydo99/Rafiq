package com.example.rafiq.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import com.example.rafiq.config.CacheConfig;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(
    classes = {
      CacheConfig.class,
      ChatRoomCacheService.class,
      ChatRoomCacheIntegrationTest.MockConfig.class
    })
class ChatRoomCacheIntegrationTest {

  private static final UUID CLASS_ID = UUID.randomUUID();

  @Configuration
  static class MockConfig {
    @Bean
    ChatRoomRepository chatRoomRepository() {
      return mock(ChatRoomRepository.class);
    }
  }

  @Autowired private ChatRoomCacheService chatRoomCacheService;
  @Autowired private ChatRoomRepository chatRoomRepository;
  @Autowired private CacheManager cacheManager;

  @BeforeEach
  void setUp() {
    cacheManager
        .getCacheNames()
        .forEach(
            name -> {
              Cache cache = cacheManager.getCache(name);
              if (cache != null) {
                cache.clear();
              }
            });
    reset(chatRoomRepository);
  }

  @Test
  void getRoomsForClass_cacheHitQueriesRepositoryOnceAndExcludesLegacySubjectRooms() {
    ChatRoomEntity general = new ChatRoomEntity(CLASS_ID, null, ChatRoomType.GENERAL);
    ChatRoomEntity announcements = new ChatRoomEntity(CLASS_ID, null, ChatRoomType.ANNOUNCEMENTS);
    ChatRoomEntity legacySubject =
        new ChatRoomEntity(CLASS_ID, UUID.randomUUID(), ChatRoomType.SUBJECT);
    when(chatRoomRepository.findAllByClassIdOrderByCreatedAtAsc(CLASS_ID))
        .thenReturn(List.of(general, announcements, legacySubject));

    List<ChatRoomEntity> first = chatRoomCacheService.getRoomsForClass(CLASS_ID);
    List<ChatRoomEntity> second = chatRoomCacheService.getRoomsForClass(CLASS_ID);

    assertThat(first).containsExactly(general, announcements);
    assertThat(second).isEqualTo(first);
    verify(chatRoomRepository, times(1)).findAllByClassIdOrderByCreatedAtAsc(CLASS_ID);
  }

  @Test
  void evictClassRooms_forcesNextCallToQueryRepositoryAgain() {
    ChatRoomEntity general = new ChatRoomEntity(CLASS_ID, null, ChatRoomType.GENERAL);
    when(chatRoomRepository.findAllByClassIdOrderByCreatedAtAsc(CLASS_ID))
        .thenReturn(List.of(general));

    chatRoomCacheService.getRoomsForClass(CLASS_ID);
    chatRoomCacheService.evictClassRooms(CLASS_ID);
    chatRoomCacheService.getRoomsForClass(CLASS_ID);

    verify(chatRoomRepository, times(2)).findAllByClassIdOrderByCreatedAtAsc(CLASS_ID);
  }
}
