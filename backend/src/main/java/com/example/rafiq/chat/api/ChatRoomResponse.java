package com.example.rafiq.chat.api;

import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import java.time.Instant;
import java.util.UUID;

/** API representation of a class chat room. */
public record ChatRoomResponse(
        UUID id,
        UUID classId,
        UUID subjectId,
        ChatRoomType roomType,
        boolean isLocked,
        int unreadCount,
        boolean isMuted,
        boolean canPinAnnouncements,
        boolean canPostAnnouncements,
        ClassRole currentUserRole,
        Integer announcementMemberCount,
        Instant createdAt) {

    public static ChatRoomResponse from(
            ChatRoomEntity room,
            int unreadCount,
            boolean muted,
            boolean canPinAnnouncements,
            boolean canPostAnnouncements) {
        return from(
                room,
                unreadCount,
                muted,
                canPinAnnouncements,
                canPostAnnouncements,
                ClassRole.MEMBER,
                null);
    }

    public static ChatRoomResponse from(
            ChatRoomEntity room,
            int unreadCount,
            boolean muted,
            boolean canPinAnnouncements,
            boolean canPostAnnouncements,
            ClassRole currentUserRole) {
        return from(
                room,
                unreadCount,
                muted,
                canPinAnnouncements,
                canPostAnnouncements,
                currentUserRole,
                null);
    }

    public static ChatRoomResponse from(
            ChatRoomEntity room,
            int unreadCount,
            boolean muted,
            boolean canPinAnnouncements,
            boolean canPostAnnouncements,
            Integer announcementMemberCount) {
        return from(
                room,
                unreadCount,
                muted,
                canPinAnnouncements,
                canPostAnnouncements,
                ClassRole.MEMBER,
                announcementMemberCount);
    }

    public static ChatRoomResponse from(
            ChatRoomEntity room,
            int unreadCount,
            boolean muted,
            boolean canPinAnnouncements,
            boolean canPostAnnouncements,
            ClassRole currentUserRole,
            Integer announcementMemberCount) {
        return new ChatRoomResponse(
                room.getId(),
                room.getClassId(),
                room.getSubjectId(),
                room.getRoomType(),
                room.isLocked(),
                unreadCount,
                muted,
                canPinAnnouncements,
                canPostAnnouncements,
                currentUserRole != null ? currentUserRole : ClassRole.MEMBER,
                announcementMemberCount,
                room.getCreatedAt());
    }
}
