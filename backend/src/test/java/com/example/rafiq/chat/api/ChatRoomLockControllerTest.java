package com.example.rafiq.chat.api;

import com.example.rafiq.chat.service.ChatRoomService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChatRoomLockControllerTest {

    private ChatRoomService chatRoomService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        chatRoomService = mock(ChatRoomService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ChatRoomLockController(chatRoomService)).build();
    }

    @Test
    void postLocksRoomAndReturnsNoContent() throws Exception {
        UUID roomId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/chat/rooms/{roomId}/lock", roomId))
                .andExpect(status().isNoContent());

        verify(chatRoomService).lockRoom(roomId);
    }

    @Test
    void deleteUnlocksRoomAndReturnsNoContent() throws Exception {
        UUID roomId = UUID.randomUUID();

        mockMvc.perform(delete("/api/v1/chat/rooms/{roomId}/lock", roomId))
                .andExpect(status().isNoContent());

        verify(chatRoomService).unlockRoom(roomId);
    }
}
