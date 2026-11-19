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

        return chatRoomRepository
                .findByClassIdAndRoomTypeAndSubjectIdIsNull(classId, ChatRoomType.GENERAL)
                .orElseGet(() -> chatRoomRepository.save(
                        new ChatRoomEntity(classId, null, ChatRoomType.GENERAL)));
    }

    private void requireMembership(UUID classId, UUID userId) {
        if (!classMembershipChecker.isMember(classId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You must be a class member to access chat");
        }
    }
}
