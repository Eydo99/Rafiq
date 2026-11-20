package com.example.rafiq.chat.service;

import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class ChatRoomService {

    private final ChatRoomRepository chatRoomRepository;
    private final ClassMembershipChecker classMembershipChecker;
    private final CurrentUserProvider currentUserProvider;

    public ChatRoomService(
            ChatRoomRepository chatRoomRepository,
            ClassMembershipChecker classMembershipChecker,
            CurrentUserProvider currentUserProvider) {
        this.chatRoomRepository = chatRoomRepository;
        this.classMembershipChecker = classMembershipChecker;
        this.currentUserProvider = currentUserProvider;
    }

    @Transactional
    public ChatRoomEntity getOrCreateGeneralRoom(UUID classId) {
        if (classId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Class ID is required");
        }

        UUID userId = currentUserProvider.getCurrentUserId();
        requireMembership(classId, userId);

        return ensureRoom(classId, ChatRoomType.GENERAL, null);
    }

    /**
     * Lists every chat room for a class, creating any missing standard rooms first.
     * Room creation is idempotent for repeated requests because each room is looked up by its
     * unique class/type/subject identity before it is saved.
     */
    @Transactional
    public List<ChatRoomEntity> listRooms(UUID classId) {
        if (classId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Class ID is required");
        }

        UUID userId = currentUserProvider.getCurrentUserId();
        requireMembership(classId, userId);

        ensureRoom(classId, ChatRoomType.GENERAL, null);
        ensureRoom(classId, ChatRoomType.ANNOUNCEMENTS, null);
        classMembershipChecker.getSubjectIds(classId).stream()
                .distinct()
                .forEach(subjectId -> ensureRoom(classId, ChatRoomType.SUBJECT, subjectId));

        return chatRoomRepository.findAllByClassIdOrderByCreatedAtAsc(classId);
    }

    private ChatRoomEntity ensureRoom(UUID classId, ChatRoomType roomType, UUID subjectId) {
        if (subjectId == null) {
            return chatRoomRepository.findByClassIdAndRoomTypeAndSubjectIdIsNull(classId, roomType)
                    .orElseGet(() -> chatRoomRepository.save(
                            new ChatRoomEntity(classId, null, roomType)));
        }

        return chatRoomRepository.findByClassIdAndRoomTypeAndSubjectId(classId, roomType, subjectId)
                .orElseGet(() -> chatRoomRepository.save(
                        new ChatRoomEntity(classId, subjectId, roomType)));
    }

    private void requireMembership(UUID classId, UUID userId) {
        if (!classMembershipChecker.isMember(classId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You must be a class member to access chat");
        }
    }
}
