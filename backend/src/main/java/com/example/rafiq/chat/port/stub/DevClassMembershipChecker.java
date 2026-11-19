package com.example.rafiq.chat.port.stub;


import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
@Profile("dev")
public class DevClassMembershipChecker implements ClassMembershipChecker {

    private static final Map<UUID, Map<UUID, ClassRole>> CLASS_ROLES = Map.of(
            DevSeedData.CLASS_1_ID, Map.of(
                    DevSeedData.LEADER_ID,    ClassRole.LEADER,
                    DevSeedData.MODERATOR_ID, ClassRole.MODERATOR,
                    DevSeedData.MEMBER_1_ID,  ClassRole.MEMBER,
                    DevSeedData.MEMBER_2_ID,  ClassRole.MEMBER
            ),
            DevSeedData.CLASS_2_ID, Map.of(
                    DevSeedData.LEADER_ID,   ClassRole.LEADER,
                    DevSeedData.MEMBER_2_ID, ClassRole.MEMBER
            )
    );

    private static final Map<UUID, List<UUID>> CLASS_SUBJECTS = Map.of(
            DevSeedData.CLASS_1_ID, List.of(DevSeedData.SUBJECT_ALGO_ID, DevSeedData.SUBJECT_OS_ID),
            DevSeedData.CLASS_2_ID, List.of(DevSeedData.SUBJECT_DB_ID)
    );

    @Override
    public boolean isMember(UUID classId, UUID userId) {
        return getRole(classId, userId).isPresent();
    }

    @Override
    public Optional<ClassRole> getRole(UUID classId, UUID userId) {
        return Optional.ofNullable(CLASS_ROLES.get(classId))
                .map(roles -> roles.get(userId));
    }

    @Override
    public List<UUID> getSubjectIds(UUID classId) {
        return CLASS_SUBJECTS.getOrDefault(classId, List.of());
    }

    @Override
    public List<UUID> getMemberIds(UUID classId) {
        Map<UUID, ClassRole> roles = CLASS_ROLES.get(classId);
        return roles == null ? List.of() : List.copyOf(roles.keySet());
    }
}