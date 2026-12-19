package com.example.rafiq.chat.api;

import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.service.ChatRoomService;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/classes/{classId}/chat/rooms")
public class ChatRoomController {

    private final ChatRoomService chatRoomService;

    public ChatRoomController(ChatRoomService chatRoomService) {
        this.chatRoomService = chatRoomService;
    }

    @GetMapping
    public List<ChatRoomResponse> listRooms(@PathVariable UUID classId) {
        ClassRole currentUserRole = chatRoomService.getCurrentUserRole(classId);
        return chatRoomService.listRoomsWithUnreadCounts(classId).stream()
                .map(
                        room ->
                                ChatRoomResponse.from(
                                        room.room(),
                                        room.unreadCount(),
                                        room.muted(),
                                        room.canPinAnnouncements(),
                                        room.canPostAnnouncements(),
                                        currentUserRole,
                                        room.announcementMemberCount(),
                                        room.lastMessage()))
                .toList();
    }
}
