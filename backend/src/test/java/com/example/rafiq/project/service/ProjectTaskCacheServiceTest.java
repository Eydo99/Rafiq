package com.example.rafiq.project.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.project.dto.ProjectAssigneeDto;
import com.example.rafiq.project.dto.ProjectTaskResponse;
import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.entity.ProjectMemberId;
import com.example.rafiq.project.entity.ProjectTask;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.enums.ProjectTaskStatus;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.repository.ProjectTaskRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProjectTaskCacheServiceTest {

    private static final UUID PROJECT_ID = UUID.randomUUID();
    private static final UUID USER_1 = UUID.randomUUID();
    private static final UUID USER_2 = UUID.randomUUID();

    @Mock private ProjectTaskRepository projectTaskRepository;
    @Mock private ProjectMemberRepository projectMemberRepository;
    @Mock private ApplicationUserRepository applicationUserRepository;

    private ProjectTaskCacheService service;

    @BeforeEach
    void setUp() {
        service =
                new ProjectTaskCacheService(
                        projectTaskRepository, projectMemberRepository, applicationUserRepository);
    }

    @Test
    void getAllTasksForProject_batchFetchesUniqueAssigneesOnceAndSortsDesc() {
        Instant t1Time = Instant.parse("2026-12-18T10:00:00Z");
        Instant t2Time = Instant.parse("2026-12-18T12:00:00Z");
        Instant t3Time = Instant.parse("2026-12-18T11:00:00Z");

        ProjectTask t1 = task("Oldest", USER_1, t1Time);
        ProjectTask t2 = task("Newest", USER_1, t2Time);
        ProjectTask t3 = task("Middle unassigned", null, t3Time);

        when(projectTaskRepository.findByProjectId(PROJECT_ID)).thenReturn(List.of(t1, t2, t3));
        when(applicationUserRepository.findAllById(Set.of(USER_1)))
                .thenReturn(List.of(userEntity(USER_1, "youssef")));

        List<ProjectTaskResponse> result = service.getAllTasksForProject(PROJECT_ID);

        verify(applicationUserRepository, times(1)).findAllById(Set.of(USER_1));
        assertThat(result)
                .extracting(ProjectTaskResponse::title)
                .containsExactly("Newest", "Middle unassigned", "Oldest");
        assertThat(result.get(0).assigneeUsername()).isEqualTo("youssef");
        assertThat(result.get(1).assigneeUsername()).isNull();
        assertThat(result.get(2).assigneeUsername()).isEqualTo("youssef");
    }

    @Test
    void getAllTasksForProject_whenNoAssignedTasks_doesNotCallFindAllById() {
        ProjectTask t1 = task("Unassigned", null, Instant.now());
        when(projectTaskRepository.findByProjectId(PROJECT_ID)).thenReturn(List.of(t1));

        List<ProjectTaskResponse> result = service.getAllTasksForProject(PROJECT_ID);

        verify(applicationUserRepository, never()).findAllById(any());
        assertThat(result).hasSize(1);
        assertThat(result.get(0).assigneeUsername()).isNull();
    }

    @Test
    void getAcceptedAssignees_batchFetchesAndSortsAlphabetically() {
        when(projectMemberRepository.findByIdProjectIdAndStatus(
                        PROJECT_ID, ProjectMemberStatus.ACCEPTED))
                .thenReturn(List.of(member(USER_1), member(USER_2)));
        when(applicationUserRepository.findAllById(Set.of(USER_1, USER_2)))
                .thenReturn(List.of(userEntity(USER_1, "zain"), userEntity(USER_2, "ahmed")));

        List<ProjectAssigneeDto> result = service.getAcceptedAssignees(PROJECT_ID);

        verify(applicationUserRepository, times(1)).findAllById(Set.of(USER_1, USER_2));
        assertThat(result)
                .extracting(ProjectAssigneeDto::username)
                .containsExactly("ahmed", "zain");
    }

    private ProjectTask task(String title, UUID assigneeId, Instant createdAt) {
        ProjectTask t = new ProjectTask();
        t.setId(UUID.randomUUID());
        t.setProjectId(PROJECT_ID);
        t.setTitle(title);
        t.setStatus(ProjectTaskStatus.TODO);
        t.setAssigneeId(assigneeId);
        t.setCreatedAt(createdAt);
        t.setUpdatedAt(createdAt);
        return t;
    }

    private ProjectMember member(UUID userId) {
        ProjectMember m = new ProjectMember();
        m.setId(new ProjectMemberId(PROJECT_ID, userId));
        m.setRole(ProjectMemberRole.MEMBER);
        m.setStatus(ProjectMemberStatus.ACCEPTED);
        return m;
    }

    private ApplicationUserEntity userEntity(UUID id, String username) {
        ApplicationUserEntity entity = new ApplicationUserEntity() {};
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "username", username);
        return entity;
    }
}
