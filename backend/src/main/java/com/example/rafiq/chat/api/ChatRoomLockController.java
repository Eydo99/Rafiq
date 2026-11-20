package com.example.rafiq.chat.api;

import com.example.rafiq.chat.service.ChatRoomService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/chat/rooms/{roomId}/lock")
public class ChatRoomLockController {

    private final ChatRoomService chatRoomService;

    public ChatRoomLockController(ChatRoomService chatRoomService) {
        this.chatRoomService = chatRoomService;
    }

    @PostMapping
    public ResponseEntity<Void> lockRoom(@PathVariable UUID roomId) {
        chatRoomService.lockRoom(roomId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> unlockRoom(@PathVariable UUID roomId) {
        chatRoomService.unlockRoom(roomId);
        return ResponseEntity.noContent().build();
    }
}
