package com.example.rafiq.chat.api;

import com.example.rafiq.chat.service.ChatPinService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/chat")
public class ChatPinController {

  private final ChatPinService pins;

  @PostMapping("/messages/{messageId}/pin")
  public ChatMessageResponse pin(@PathVariable UUID messageId) {
    return ChatMessageResponse.from(pins.pin(messageId));
  }

  @DeleteMapping("/messages/{messageId}/pin")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void unpin(@PathVariable UUID messageId) {
    pins.unpin(messageId);
  }

  @GetMapping("/rooms/{roomId}/pinned")
  public List<ChatMessageResponse> listPinned(@PathVariable UUID roomId) {
    return pins.listPinned(roomId).stream().map(ChatMessageResponse::from).toList();
  }
}
