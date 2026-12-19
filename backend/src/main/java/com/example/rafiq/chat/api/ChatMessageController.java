package com.example.rafiq.chat.api;

import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import com.example.rafiq.chat.service.ChatMessageService;
import com.example.rafiq.chat.service.ChatMessageService.DeadlineDetails;
import com.example.rafiq.chat.websocket.ChatBroadcaster;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/chat/rooms/{roomId}/messages")
public class ChatMessageController {

  private final ChatMessageService messageService;
  private final ChatRoomRepository rooms;
  private final ChatBroadcaster broadcaster;

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ChatMessageResponse sendMessage(
      @PathVariable UUID roomId, @RequestBody SendMessageRequest request) {
    var saved =
        request.hasDeadlineDetails()
            ? messageService.sendDeadlineAnnouncement(
                roomId,
                request.body(),
                request.replyToId(),
                new DeadlineDetails(
                    request.announcementTitle(), request.subjectId(), request.deadline()))
            : messageService.sendMessage(roomId, request.body(), request.replyToId());
    UUID classId = rooms.findById(roomId).map(ChatRoomEntity::getClassId).orElseThrow();
    broadcaster.broadcastMessageCreated(classId, saved, null);
    return ChatMessageResponse.from(saved);
  }

  public record SendMessageRequest(
      String body, UUID replyToId, String announcementTitle, UUID subjectId, Instant deadline) {
    boolean hasDeadlineDetails() {
      return announcementTitle != null || subjectId != null || deadline != null;
    }
  }
}
