package com.example.rafiq.chat.port.adapter;

import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Real database-backed {@link ClassMembershipChecker} reading from {@code course},
 * {@code student_course}, and {@code app_user_role}.
 */
@Component
@Primary
public class JdbcClassMembershipChecker implements ClassMembershipChecker {

    private final JdbcTemplate jdbcTemplate;

    public JdbcClassMembershipChecker(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean isMember(UUID classId, UUID userId) {
        return getRole(classId, userId).isPresent();
    }

    @Override
    public Optional<ClassRole> getRole(UUID classId, UUID userId) {
        if (classId == null || userId == null) {
            return Optional.empty();
        }

        List<String> classRoles =
                jdbcTemplate.queryForList(
                        "SELECT class_role FROM student_course WHERE course_id = ? AND user_id = ?",
                        String.class,
                        classId,
                        userId);

        if (!classRoles.isEmpty()) {
            String raw = classRoles.getFirst();
            if ("LEADER".equalsIgnoreCase(raw)) {
                return Optional.of(ClassRole.LEADER);
            }
            if ("MODERATOR".equalsIgnoreCase(raw)) {
                return Optional.of(ClassRole.MODERATOR);
            }
            return Optional.of(ClassRole.MEMBER);
        }

        List<String> appRoles =
                jdbcTemplate.queryForList(
                        "SELECT role_code FROM app_user_role WHERE user_id = ?",
                        String.class,
                        userId);

        boolean isAdmin = appRoles.stream().anyMatch(r -> "ADMIN".equalsIgnoreCase(r));
        if (isAdmin && courseExists(classId)) {
            return Optional.of(ClassRole.LEADER);
        }

        return Optional.empty();
    }

    @Override
    public List<UUID> getSubjectIds(UUID classId) {
        if (classId == null || !courseExists(classId)) {
            return List.of();
        }
        return List.of(classId);
    }

    @Override
    public List<UUID> getMemberIds(UUID classId) {
        if (classId == null) {
            return List.of();
        }
        return jdbcTemplate.queryForList(
                "SELECT user_id FROM student_course WHERE course_id = ?", UUID.class, classId);
    }

    private boolean isEnrolled(UUID classId, UUID userId) {
        Integer count =
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM student_course WHERE course_id = ? AND user_id = ?",
                        Integer.class,
                        classId,
                        userId);
        return count != null && count > 0;
    }

    private boolean courseExists(UUID classId) {
        Integer count =
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM course WHERE id = ?", Integer.class, classId);
        return count != null && count > 0;
    }
}
