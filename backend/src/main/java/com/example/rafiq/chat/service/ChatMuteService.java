package com.example.rafiq.chat.service;

import com.example.rafiq.chat.api.ChatMuteResponse;
import com.example.rafiq.chat.config.CachedMuteStatus;
import com.example.rafiq.chat.config.MuteCacheKey;
import com.example.rafiq.chat.enums.ChatModerationAction;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.enums.MuteDuration;
import com.example.rafiq.chat.persistence.ChatMuteEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.repository.ChatMuteRepository;
import com.github.benmanes.caffeine.cache.Cache;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ChatMuteService {

    private final ChatMuteRepository muteRepository;
    private final ClassMembershipChecker membershipChecker;
    private final ChatAuditLogService auditLogService;
    private final Cache<MuteCacheKey, CachedMuteStatus> userMuteCache;
    private final Clock clock;

    public ChatMuteService(
            ChatMuteRepository muteRepository,
            ClassMembershipChecker membershipChecker,
            ChatAuditLogService auditLogService,
            Cache<MuteCacheKey, CachedMuteStatus> userMuteCache,
            Clock clock) {
        this.muteRepository = muteRepository;
        this.membershipChecker = membershipChecker;
        this.auditLogService = auditLogService;
        this.userMuteCache = userMuteCache;
        this.clock = clock;
    }

    @Transactional
    public ChatMuteResponse muteUser(
            UUID classId, UUID targetUserId, UUID actorId, MuteDuration duration, String reason) {
        ClassRole actorRole = requireStaffRole(classId, actorId);

        if (actorId.equals(targetUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot mute yourself");
        }

        ClassRole targetRole =
                membershipChecker
                        .getRole(classId, targetUserId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target user not in class"));

        enforceHierarchy(actorRole, targetRole);

        Instant now = Instant.now(clock);
        if (muteRepository.findActiveMute(classId, targetUserId, now).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User is already muted");
        }

        Instant expiresAt =
                switch (duration) {
                    case ONE_HOUR -> now.plusSeconds(3600);
                    case ONE_DAY -> now.plusSeconds(86400);
                    case INDEFINITE -> null;
                };

        ChatMuteEntity mute = new ChatMuteEntity();
        mute.setClassId(classId);
        mute.setUserId(targetUserId);
        mute.setMutedBy(actorId);
        mute.setReason(reason);
        mute.setExpiresAt(expiresAt);
        muteRepository.save(mute);
        userMuteCache.invalidate(new MuteCacheKey(classId, targetUserId));

        auditLogService.log(
                classId, null, null, actorId, targetUserId, ChatModerationAction.MUTE_USER, reason);

        return new ChatMuteResponse(targetUserId, expiresAt, reason);
    }

    @Transactional
    public void unmuteUser(UUID classId, UUID targetUserId, UUID actorId) {
        ClassRole actorRole = requireStaffRole(classId, actorId);

        membershipChecker
                .getRole(classId, targetUserId)
                .ifPresent(targetRole -> enforceHierarchy(actorRole, targetRole));

        Instant now = Instant.now(clock);
        ChatMuteEntity activeMute =
                muteRepository
                        .findActiveMute(classId, targetUserId, now)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "User is not muted"));

        activeMute.setLiftedAt(now);
        muteRepository.save(activeMute);
        userMuteCache.invalidate(new MuteCacheKey(classId, targetUserId));

        auditLogService.log(
                classId, null, null, actorId, targetUserId, ChatModerationAction.UNMUTE_USER, null);
    }

    @Transactional(readOnly = true)
    public boolean isUserMuted(UUID classId, UUID userId) {
        MuteCacheKey key = new MuteCacheKey(classId, userId);
        CachedMuteStatus status =
                userMuteCache.get(key, k -> loadMuteStatus(classId, userId));
        if (!status.muted()) {
            return false;
        }
        if (status.expiresAt() == null) {
            return true;
        }
        return status.expiresAt().isAfter(Instant.now(clock));
    }

    private CachedMuteStatus loadMuteStatus(UUID classId, UUID userId) {
        return muteRepository
                .findActiveMute(classId, userId, Instant.now(clock))
                .map(mute -> new CachedMuteStatus(true, mute.getExpiresAt()))
                .orElseGet(() -> new CachedMuteStatus(false, null));
    }

    private ClassRole requireStaffRole(UUID classId, UUID actorId) {
        ClassRole role =
                membershipChecker
                        .getRole(classId, actorId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a class member"));
        if (role != ClassRole.LEADER && role != ClassRole.MODERATOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only leaders and moderators can mute");
        }
        return role;
    }

    private void enforceHierarchy(ClassRole actorRole, ClassRole targetRole) {
        if (targetRole == ClassRole.LEADER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot mute a leader");
        }
        if (actorRole == ClassRole.MODERATOR && targetRole != ClassRole.MEMBER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Moderators can only mute members");
        }
    }
}
