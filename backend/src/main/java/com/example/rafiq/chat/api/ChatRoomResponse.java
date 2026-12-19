package com.example.rafiq.chat.api;

import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.repository.ChatRoomLastMessageProjection;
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
        Instant createdAt,
        LastMessage lastMessage) {

    public record LastMessage(
            UUID id,
            String content,
            UUID senderId,
            String senderUsername,
            Instant createdAt,
            boolean deleted,
            boolean hasAttachment) {

        public static LastMessage from(ChatRoomLastMessageProjection projection) {
            if (projection == null) {
                return null;
            }
            boolean deleted = projection.isDeleted();
            String username =
                    projection.getSenderUsername() != null
                            ? projection.getSenderUsername()
                            : "Unknown User";
            return new LastMessage(
                    projection.getMessageId(),
                    deleted ? null : projection.getContent(),
                    projection.getSenderId(),
                    username,
                    projection.getCreatedAt(),
                    deleted,
                    !deleted && projection.isHasAttachment());
        }
    }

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
                null,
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
                null,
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
                announcementMemberCount,
                null);
    }

    public static ChatRoomResponse from(
            ChatRoomEntity room,
            int unreadCount,
            boolean muted,
            boolean canPinAnnouncements,
            boolean canPostAnnouncements,
            ClassRole currentUserRole,
            Integer announcementMemberCount) {
        return from(
                room,
                unreadCount,
                muted,
                canPinAnnouncements,
                canPostAnnouncements,
                currentUserRole,
                announcementMemberCount,
                null);
    }

    public static ChatRoomResponse from(
            ChatRoomEntity room,
            int unreadCount,
            boolean muted,
            boolean canPinAnnouncements,
            boolean canPostAnnouncements,
            ClassRole currentUserRole,
            Integer announcementMemberCount,
            LastMessage lastMessage) {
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
                room.getCreatedAt(),
                lastMessage);
    }
}
