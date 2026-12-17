package com.example.rafiq.chat.api;

import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.service.ChatMuteService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/classes/{classId}/chat/mutes")
public class ChatMuteController {

    private final ChatMuteService chatMuteService;
    private final CurrentUserProvider currentUserProvider;

    public ChatMuteController(
            ChatMuteService chatMuteService, CurrentUserProvider currentUserProvider) {
        this.chatMuteService = chatMuteService;
        this.currentUserProvider = currentUserProvider;
    }

    @PostMapping
    public ResponseEntity<ChatMuteResponse> muteUser(
            @PathVariable UUID classId, @Valid @RequestBody ChatMuteRequest request) {
        UUID currentUserId = currentUserProvider.getCurrentUserId();
        ChatMuteResponse response =
                chatMuteService.muteUser(
                        classId, request.userId(), currentUserId, request.duration(), request.reason());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> unmuteUser(
            @PathVariable UUID classId, @PathVariable UUID userId) {
        UUID currentUserId = currentUserProvider.getCurrentUserId();
        chatMuteService.unmuteUser(classId, userId, currentUserId);
        return ResponseEntity.noContent().build();
    }
}
