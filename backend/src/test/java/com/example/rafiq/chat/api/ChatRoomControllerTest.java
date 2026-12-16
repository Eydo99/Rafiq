package com.example.rafiq.chat.api;

import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.service.ChatRoomService;
import com.example.rafiq.chat.service.ChatRoomWithUnreadCount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChatRoomControllerTest {

    private ChatRoomService chatRoomService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        chatRoomService = mock(ChatRoomService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ChatRoomController(chatRoomService)).build();
    }

    @Test
    void listsRoomMetadataAsJsonForClass() throws Exception {
        UUID classId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        ChatRoomEntity room = mock(ChatRoomEntity.class);
        when(room.getId()).thenReturn(roomId);
        when(room.getClassId()).thenReturn(classId);
        when(room.getRoomType()).thenReturn(ChatRoomType.GENERAL);
        when(room.isLocked()).thenReturn(false);
        when(chatRoomService.listRoomsWithUnreadCounts(classId))
                .thenReturn(List.of(new ChatRoomWithUnreadCount(room, 0, false)));

        mockMvc.perform(get("/api/v1/classes/{classId}/chat/rooms", classId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(roomId.toString()))
                .andExpect(jsonPath("$[0].classId").value(classId.toString()))
                .andExpect(jsonPath("$[0].roomType").value("GENERAL"))
                .andExpect(jsonPath("$[0].isLocked").value(false))
                .andExpect(jsonPath("$[0].unreadCount").value(0))
                .andExpect(jsonPath("$[0].isMuted").value(false));

        verify(chatRoomService).listRoomsWithUnreadCounts(classId);
    }

    @Test
    void rejectsAClassIdThatIsNotAUuid() throws Exception {
        mockMvc.perform(get("/api/v1/classes/not-a-uuid/chat/rooms"))
                .andExpect(status().isBadRequest());
    }
}
