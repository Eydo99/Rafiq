package com.example.rafiq.chat.api;

import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.service.ChatModerationService;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/classes/{classId}/chat/rooms/{roomId}/messages")
public class ChatModerationController {

  private final ChatModerationService chatModerationService;
  private final CurrentUserProvider currentUserProvider;

  public ChatModerationController(
      ChatModerationService chatModerationService, CurrentUserProvider currentUserProvider) {
    this.chatModerationService = chatModerationService;
    this.currentUserProvider = currentUserProvider;
  }

  @DeleteMapping("/{messageId}")
  public ResponseEntity<Void> deleteMessage(
      @PathVariable UUID classId,
      @PathVariable UUID roomId,
      @PathVariable UUID messageId,
      @RequestParam(required = false) String reason) {
    UUID currentUserId = currentUserProvider.getCurrentUserId();
    chatModerationService.deleteMessage(classId, roomId, messageId, currentUserId, reason);
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/{messageId}/undo")
  public ResponseEntity<Void> undoDeleteMessage(
      @PathVariable UUID classId, @PathVariable UUID roomId, @PathVariable UUID messageId) {
    UUID currentUserId = currentUserProvider.getCurrentUserId();
    chatModerationService.undoDeleteMessage(classId, roomId, messageId, currentUserId);
    return ResponseEntity.noContent().build();
  }
}
