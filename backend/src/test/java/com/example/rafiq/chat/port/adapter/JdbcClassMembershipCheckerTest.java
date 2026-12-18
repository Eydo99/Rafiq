package com.example.rafiq.chat.port.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.example.rafiq.chat.enums.ClassRole;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class JdbcClassMembershipCheckerTest {

    private static final UUID COURSE_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();

    private static final String CLASS_ROLE_SQL =
            "SELECT class_role FROM student_course WHERE course_id = ? AND user_id = ?";
    private static final String APP_ROLE_SQL =
            "SELECT role_code FROM app_user_role WHERE user_id = ?";

    @Mock private JdbcTemplate jdbcTemplate;

    private JdbcClassMembershipChecker checker;

    @BeforeEach
    void setUp() {
        checker = new JdbcClassMembershipChecker(jdbcTemplate);
    }

    @Test
    void enrolledStudent_returnsMemberRoleAndIsMemberTrue() {
        when(jdbcTemplate.queryForList(
                        eq(CLASS_ROLE_SQL), eq(String.class), eq(COURSE_ID), eq(USER_ID)))
                .thenReturn(List.of("MEMBER"));

        assertThat(checker.getRole(COURSE_ID, USER_ID)).contains(ClassRole.MEMBER);
        assertThat(checker.isMember(COURSE_ID, USER_ID)).isTrue();
    }

    @Test
    void enrolledLeader_returnsLeaderRole() {
        when(jdbcTemplate.queryForList(
                        eq(CLASS_ROLE_SQL), eq(String.class), eq(COURSE_ID), eq(USER_ID)))
                .thenReturn(List.of("LEADER"));

        assertThat(checker.getRole(COURSE_ID, USER_ID)).contains(ClassRole.LEADER);
    }

    @Test
    void enrolledModerator_returnsModeratorRole() {
        when(jdbcTemplate.queryForList(
                        eq(CLASS_ROLE_SQL), eq(String.class), eq(COURSE_ID), eq(USER_ID)))
                .thenReturn(List.of("MODERATOR"));

        assertThat(checker.getRole(COURSE_ID, USER_ID)).contains(ClassRole.MODERATOR);
    }

    @Test
    void adminUser_onExistingCourse_returnsLeaderRole() {
        when(jdbcTemplate.queryForList(
                        eq(CLASS_ROLE_SQL), eq(String.class), eq(COURSE_ID), eq(USER_ID)))
                .thenReturn(List.of());
        when(jdbcTemplate.queryForList(eq(APP_ROLE_SQL), eq(String.class), eq(USER_ID)))
                .thenReturn(List.of("ADMIN"));
        when(jdbcTemplate.queryForObject(
                        eq("SELECT COUNT(*) FROM course WHERE id = ?"),
                        eq(Integer.class),
                        eq(COURSE_ID)))
                .thenReturn(1);

        assertThat(checker.getRole(COURSE_ID, USER_ID)).contains(ClassRole.LEADER);
    }

    @Test
    void unenrolledStudent_returnsEmptyRoleAndIsMemberFalse() {
        when(jdbcTemplate.queryForList(
                        eq(CLASS_ROLE_SQL), eq(String.class), eq(COURSE_ID), eq(USER_ID)))
                .thenReturn(List.of());
        when(jdbcTemplate.queryForList(eq(APP_ROLE_SQL), eq(String.class), eq(USER_ID)))
                .thenReturn(List.of("STUDENT"));

        assertThat(checker.getRole(COURSE_ID, USER_ID)).isEmpty();
        assertThat(checker.isMember(COURSE_ID, USER_ID)).isFalse();
    }

    @Test
    void getSubjectIds_returnsCourseIdWhenCourseExists() {
        when(jdbcTemplate.queryForObject(
                        eq("SELECT COUNT(*) FROM course WHERE id = ?"),
                        eq(Integer.class),
                        eq(COURSE_ID)))
                .thenReturn(1);

        assertThat(checker.getSubjectIds(COURSE_ID)).containsExactly(COURSE_ID);
    }

    @Test
    void getMemberIds_returnsEnrolledUsers() {
        UUID member2 = UUID.randomUUID();
        when(jdbcTemplate.queryForList(anyString(), eq(UUID.class), eq(COURSE_ID)))
                .thenReturn(List.of(USER_ID, member2));

        assertThat(checker.getMemberIds(COURSE_ID)).containsExactly(USER_ID, member2);
    }

    @Test
    void nullInputs_returnEmpty() {
        assertThat(checker.getRole(null, USER_ID)).isEqualTo(Optional.empty());
        assertThat(checker.getRole(COURSE_ID, null)).isEqualTo(Optional.empty());
        assertThat(checker.getSubjectIds(null)).isEmpty();
        assertThat(checker.getMemberIds(null)).isEmpty();
    }
}
