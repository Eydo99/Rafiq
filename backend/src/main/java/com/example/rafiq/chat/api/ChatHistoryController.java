package com.example.rafiq.chat.api;

import com.example.rafiq.chat.service.ChatHistoryService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/chat/rooms/{roomId}/messages")
public class ChatHistoryController {

    private final ChatHistoryService chatHistoryService;

    public ChatHistoryController(ChatHistoryService chatHistoryService) {
        this.chatHistoryService = chatHistoryService;
    }

    @GetMapping
    public MessagePageResponse getHistory(
            @PathVariable UUID roomId,
            @RequestParam(required = false) String before,
            @RequestParam(required = false) UUID after,
            @RequestParam(required = false) Integer limit) {

        if (before != null && after != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Cannot specify both 'before' and 'after' parameters");
        }

        if (after != null) {
            return chatHistoryService.getMessagesAfter(roomId, after, limit);
        }

        return chatHistoryService.getHistory(roomId, before, limit);
    }
}