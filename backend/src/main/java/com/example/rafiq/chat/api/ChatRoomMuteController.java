package com.example.rafiq.chat.api;

import com.example.rafiq.chat.service.ChatRoomService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/chat/rooms/{roomId}/mute")
public class ChatRoomMuteController {

    private final ChatRoomService chatRoomService;

    public ChatRoomMuteController(ChatRoomService chatRoomService) {
        this.chatRoomService = chatRoomService;
    }

    @PutMapping
    public ChatRoomMuteResponse setMuted(
            @PathVariable UUID roomId,
            @Valid @RequestBody ChatRoomMuteRequest request) {
        chatRoomService.setRoomMuted(roomId, request.muted());
        return new ChatRoomMuteResponse(roomId, request.muted());
    }
}
