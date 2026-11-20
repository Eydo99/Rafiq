package com.example.rafiq.chat.api;

import com.example.rafiq.chat.service.ChatHistoryService;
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

class ChatHistoryControllerTest {

    private final ChatHistoryService chatHistoryService = mock(ChatHistoryService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                new ChatHistoryController(chatHistoryService)).build();
    }

    @Test
    void bindsPathAndQueryParametersAndReturnsPage() throws Exception {
        UUID roomId = UUID.randomUUID();
        MessagePageResponse response = new MessagePageResponse(List.of(), "next-page", true);
        when(chatHistoryService.getHistory(roomId, "cursor-value", 25)).thenReturn(response);

        mockMvc.perform(get("/api/v1/chat/rooms/{roomId}/messages", roomId)
                        .param("before", "cursor-value")
                        .param("limit", "25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages").isArray())
                .andExpect(jsonPath("$.nextCursor").value("next-page"))
                .andExpect(jsonPath("$.hasMore").value(true));

        verify(chatHistoryService).getHistory(roomId, "cursor-value", 25);
    }
}
