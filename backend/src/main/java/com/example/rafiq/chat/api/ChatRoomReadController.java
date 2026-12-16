package com.example.rafiq.chat.api;

import com.example.rafiq.chat.service.ChatRoomReadResult;
import com.example.rafiq.chat.service.ChatRoomService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/chat/rooms/{roomId}/read")
public class ChatRoomReadController {

    private final ChatRoomService chatRoomService;

    public ChatRoomReadController(ChatRoomService chatRoomService) {
        this.chatRoomService = chatRoomService;
    }

    @PostMapping
    public ChatRoomReadResponse markRoomRead(@PathVariable UUID roomId) {
        ChatRoomReadResult result = chatRoomService.markRoomRead(roomId);
        return new ChatRoomReadResponse(
                result.previousReadMessageId(), result.lastReadMessageId());
    }
}
