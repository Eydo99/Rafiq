package com.example.rafiq.project.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.project.dto.CreateProjectTaskRequest;
import com.example.rafiq.project.dto.ProjectAssigneeDto;
import com.example.rafiq.project.dto.ProjectTaskResponse;
import com.example.rafiq.project.dto.UpdateProjectTaskRequest;
import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.entity.ProjectMemberId;
import com.example.rafiq.project.entity.ProjectTask;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.enums.ProjectTaskStatus;
import com.example.rafiq.project.event.ProjectEvents;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.repository.ProjectTaskRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ProjectTaskServiceTest {

    private static final UUID PROJECT_ID = UUID.randomUUID();
    private static final UUID OTHER_PROJECT_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID ASSIGNEE_ID = UUID.randomUUID();
    private static final UUID TASK_ID = UUID.randomUUID();

    @Mock private ProjectAccessService projectAccessService;
    @Mock private ProjectTaskRepository projectTaskRepository;
    @Mock private ProjectMemberRepository projectMemberRepository;
    @Mock private ApplicationUserRepository applicationUserRepository;
    @Mock private ProjectTaskCacheService projectTaskCacheService;
    @Mock private ProjectEvents projectEvents;

    private ProjectTaskService service;

    @BeforeEach
    void setUp() {
        service =
                new ProjectTaskService(
                        projectAccessService,
                        projectTaskRepository,
                        projectMemberRepository,
                        applicationUserRepository,
                        projectTaskCacheService,
                        projectEvents);
    }

    // --- Access control & fail-fast ---

    @Test
    void allMethods_whenRequireMemberThrowsForbidden_propagateAndDoNotTouchReposOrCache() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a member"))
                .when(projectAccessService)
                .requireMember(PROJECT_ID, USER_ID);

        assertThatThrownBy(() -> service.listTasks(PROJECT_ID, USER_ID, null, null))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        assertThatThrownBy(() -> service.listAssignees(PROJECT_ID, USER_ID))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        assertThatThrownBy(
                        () ->
                                service.createTask(
                                        PROJECT_ID,
                                        USER_ID,
                                        new CreateProjectTaskRequest("Title", null, null, null, null)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        assertThatThrownBy(
                        () ->
                                service.updateTask(
                                        PROJECT_ID,
                                        TASK_ID,
                                        USER_ID,
                                        new UpdateProjectTaskRequest(
                                                "New", null, null, null, null, null, null)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        assertThatThrownBy(() -> service.deleteTask(PROJECT_ID, TASK_ID, USER_ID))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        verifyNoInteractions(projectTaskRepository, projectTaskCacheService, projectEvents);
    }

    @Test
    void listAssignees_requiresMemberAndDelegatesToCache() {
        List<ProjectAssigneeDto> expected = List.of(new ProjectAssigneeDto(USER_ID, "youssef"));
        when(projectTaskCacheService.getAcceptedAssignees(PROJECT_ID)).thenReturn(expected);

        List<ProjectAssigneeDto> result = service.listAssignees(PROJECT_ID, USER_ID);

        verify(projectAccessService).requireMember(PROJECT_ID, USER_ID);
        assertThat(result).isEqualTo(expected);
    }

    // --- In-memory filtering ---

    @Test
    void listTasks_filtersByStatusAndAssigneeInMemory() {
        UUID otherAssignee = UUID.randomUUID();
        ProjectTaskResponse t1 = taskDto(ProjectTaskStatus.TODO, ASSIGNEE_ID);
        ProjectTaskResponse t2 = taskDto(ProjectTaskStatus.DOING, ASSIGNEE_ID);
        ProjectTaskResponse t3 = taskDto(ProjectTaskStatus.TODO, otherAssignee);
        ProjectTaskResponse t4 = taskDto(ProjectTaskStatus.DONE, null);
        when(projectTaskCacheService.getAllTasksForProject(PROJECT_ID))
                .thenReturn(List.of(t1, t2, t3, t4));

        assertThat(service.listTasks(PROJECT_ID, USER_ID, null, null))
                .containsExactly(t1, t2, t3, t4);
        assertThat(service.listTasks(PROJECT_ID, USER_ID, ProjectTaskStatus.TODO, null))
                .containsExactly(t1, t3);
        assertThat(service.listTasks(PROJECT_ID, USER_ID, null, ASSIGNEE_ID))
                .containsExactly(t1, t2);
        assertThat(service.listTasks(PROJECT_ID, USER_ID, ProjectTaskStatus.TODO, ASSIGNEE_ID))
                .containsExactly(t1);
    }

    // --- Create task & assignment rules ---

    @Test
    void createTask_unassignedDefaultsStatusToTodoAndEvictsCache() {
        when(projectTaskRepository.save(any(ProjectTask.class)))
                .thenAnswer(
                        inv -> {
                            ProjectTask t = inv.getArgument(0);
                            t.setId(TASK_ID);
                            return t;
                        });

        ProjectTaskResponse res =
                service.createTask(
                        PROJECT_ID,
                        USER_ID,
                        new CreateProjectTaskRequest("  Write docs  ", "Details", null, null, null));

        assertThat(res.id()).isEqualTo(TASK_ID);
        assertThat(res.projectId()).isEqualTo(PROJECT_ID);
        assertThat(res.title()).isEqualTo("Write docs");
        assertThat(res.status()).isEqualTo(ProjectTaskStatus.TODO);
        assertThat(res.assigneeId()).isNull();
        assertThat(res.assigneeUsername()).isNull();
        assertThat(res.createdBy()).isEqualTo(USER_ID);
        verify(projectTaskCacheService).evictProjectTasks(PROJECT_ID);
        verify(projectEvents).tasksChanged(PROJECT_ID, USER_ID);
    }

    @Test
    void createTask_withAcceptedAssigneeResolvesUsernameAndEvictsCache() {
        when(projectMemberRepository.findByIdProjectIdAndIdUserId(PROJECT_ID, ASSIGNEE_ID))
                .thenReturn(Optional.of(member(ASSIGNEE_ID, ProjectMemberStatus.ACCEPTED)));
        when(applicationUserRepository.findById(ASSIGNEE_ID))
                .thenReturn(Optional.of(userEntity(ASSIGNEE_ID, "ahmed")));
        when(projectTaskRepository.save(any(ProjectTask.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectTaskResponse res =
                service.createTask(
                        PROJECT_ID,
                        USER_ID,
                        new CreateProjectTaskRequest(
                                "Build API", null, ProjectTaskStatus.DOING, ASSIGNEE_ID, null));

        assertThat(res.status()).isEqualTo(ProjectTaskStatus.DOING);
        assertThat(res.assigneeId()).isEqualTo(ASSIGNEE_ID);
        assertThat(res.assigneeUsername()).isEqualTo("ahmed");
        verify(projectTaskCacheService).evictProjectTasks(PROJECT_ID);
        verify(projectEvents).tasksChanged(PROJECT_ID, USER_ID);
    }

    @Test
    void createTask_withPendingOrNonMemberAssigneeThrowsBadRequest() {
        when(projectMemberRepository.findByIdProjectIdAndIdUserId(PROJECT_ID, ASSIGNEE_ID))
                .thenReturn(Optional.of(member(ASSIGNEE_ID, ProjectMemberStatus.PENDING)));

        assertThatThrownBy(
                        () ->
                                service.createTask(
                                        PROJECT_ID,
                                        USER_ID,
                                        new CreateProjectTaskRequest(
                                                "Task", null, null, ASSIGNEE_ID, null)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        when(projectMemberRepository.findByIdProjectIdAndIdUserId(PROJECT_ID, ASSIGNEE_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(
                        () ->
                                service.createTask(
                                        PROJECT_ID,
                                        USER_ID,
                                        new CreateProjectTaskRequest(
                                                "Task", null, null, ASSIGNEE_ID, null)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        verify(projectTaskRepository, never()).save(any());
        verify(projectTaskCacheService, never()).evictProjectTasks(any());
        verifyNoInteractions(projectEvents);
    }

    // --- Update task ---

    @Test
    void updateTask_statusOnlyPreservesAssigneeAndDueDate() {
        Instant due = Instant.parse("2026-12-25T10:00:00Z");
        ProjectTask existing = existingTask(PROJECT_ID, ASSIGNEE_ID, due);
        when(projectTaskRepository.findById(TASK_ID)).thenReturn(Optional.of(existing));
        when(projectTaskRepository.save(any(ProjectTask.class))).thenAnswer(inv -> inv.getArgument(0));
        when(applicationUserRepository.findById(ASSIGNEE_ID))
                .thenReturn(Optional.of(userEntity(ASSIGNEE_ID, "ahmed")));

        ProjectTaskResponse res =
                service.updateTask(
                        PROJECT_ID,
                        TASK_ID,
                        USER_ID,
                        new UpdateProjectTaskRequest(
                                null, null, ProjectTaskStatus.REVIEW, null, null, null, null));

        assertThat(res.status()).isEqualTo(ProjectTaskStatus.REVIEW);
        assertThat(res.assigneeId()).isEqualTo(ASSIGNEE_ID);
        assertThat(res.dueDate()).isEqualTo(due);
        verify(projectTaskCacheService).evictProjectTasks(PROJECT_ID);
        verify(projectEvents).tasksChanged(PROJECT_ID, USER_ID);
    }

    @Test
    void updateTask_reassignAcceptedSucceeds_pendingOrNonMemberThrowsBadRequest() {
        ProjectTask existing = existingTask(PROJECT_ID, null, null);
        when(projectTaskRepository.findById(TASK_ID)).thenReturn(Optional.of(existing));
        when(projectMemberRepository.findByIdProjectIdAndIdUserId(PROJECT_ID, ASSIGNEE_ID))
                .thenReturn(Optional.of(member(ASSIGNEE_ID, ProjectMemberStatus.ACCEPTED)));
        when(projectTaskRepository.save(any(ProjectTask.class))).thenAnswer(inv -> inv.getArgument(0));
        when(applicationUserRepository.findById(ASSIGNEE_ID))
                .thenReturn(Optional.of(userEntity(ASSIGNEE_ID, "ahmed")));

        ProjectTaskResponse res =
                service.updateTask(
                        PROJECT_ID,
                        TASK_ID,
                        USER_ID,
                        new UpdateProjectTaskRequest(
                                null, null, null, ASSIGNEE_ID, null, null, null));
        assertThat(res.assigneeId()).isEqualTo(ASSIGNEE_ID);
        verify(projectTaskCacheService).evictProjectTasks(PROJECT_ID);

        when(projectMemberRepository.findByIdProjectIdAndIdUserId(PROJECT_ID, ASSIGNEE_ID))
                .thenReturn(Optional.of(member(ASSIGNEE_ID, ProjectMemberStatus.PENDING)));

        assertThatThrownBy(
                        () ->
                                service.updateTask(
                                        PROJECT_ID,
                                        TASK_ID,
                                        USER_ID,
                                        new UpdateProjectTaskRequest(
                                                null, null, null, ASSIGNEE_ID, null, null, null)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void updateTask_clearAssigneeAndClearDueDate() {
        Instant due = Instant.parse("2026-12-25T10:00:00Z");
        ProjectTask existing = existingTask(PROJECT_ID, ASSIGNEE_ID, due);
        when(projectTaskRepository.findById(TASK_ID)).thenReturn(Optional.of(existing));
        when(projectTaskRepository.save(any(ProjectTask.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectTaskResponse res =
                service.updateTask(
                        PROJECT_ID,
                        TASK_ID,
                        USER_ID,
                        new UpdateProjectTaskRequest(
                                null, null, null, null, true, null, true));

        assertThat(res.assigneeId()).isNull();
        assertThat(res.dueDate()).isNull();
        verify(projectTaskCacheService).evictProjectTasks(PROJECT_ID);
        verify(projectEvents).tasksChanged(PROJECT_ID, USER_ID);
    }

    @Test
    void updateTask_blankTitleThrowsBadRequest() {
        ProjectTask existing = existingTask(PROJECT_ID, null, null);
        when(projectTaskRepository.findById(TASK_ID)).thenReturn(Optional.of(existing));

        assertThatThrownBy(
                        () ->
                                service.updateTask(
                                        PROJECT_ID,
                                        TASK_ID,
                                        USER_ID,
                                        new UpdateProjectTaskRequest(
                                                "   ", null, null, null, null, null, null)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        verify(projectTaskRepository, never()).save(any());
        verify(projectTaskCacheService, never()).evictProjectTasks(any());
        verifyNoInteractions(projectEvents);
    }

    @Test
    void updateTask_missingOrCrossProjectThrowsNotFound() {
        when(projectTaskRepository.findById(TASK_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(
                        () ->
                                service.updateTask(
                                        PROJECT_ID,
                                        TASK_ID,
                                        USER_ID,
                                        new UpdateProjectTaskRequest(
                                                "New", null, null, null, null, null, null)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        when(projectTaskRepository.findById(TASK_ID))
                .thenReturn(Optional.of(existingTask(OTHER_PROJECT_ID, null, null)));
        assertThatThrownBy(
                        () ->
                                service.updateTask(
                                        PROJECT_ID,
                                        TASK_ID,
                                        USER_ID,
                                        new UpdateProjectTaskRequest(
                                                "New", null, null, null, null, null, null)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        verify(projectTaskRepository, never()).save(any());
        verify(projectTaskCacheService, never()).evictProjectTasks(any());
        verifyNoInteractions(projectEvents);
    }

    @Test
    void createTask_withPastDueDate_throwsBadRequest() {
        Instant pastDue = Instant.now().minusSeconds(3600);
        CreateProjectTaskRequest req =
                new CreateProjectTaskRequest("Past task", null, null, null, pastDue);

        assertThatThrownBy(() -> service.createTask(PROJECT_ID, USER_ID, req))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(
                        ex -> {
                            ResponseStatusException rse = (ResponseStatusException) ex;
                            assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                            assertThat(rse.getReason()).isEqualTo("Due date cannot be in the past");
                        });

        verify(projectTaskRepository, never()).save(any());
        verify(projectTaskCacheService, never()).evictProjectTasks(any());
        verifyNoInteractions(projectEvents);
    }

    @Test
    void updateTask_whenChangingDueDateToPast_throwsBadRequest() {
        ProjectTask existing = existingTask(PROJECT_ID, null, Instant.now().plusSeconds(86400));
        when(projectTaskRepository.findById(TASK_ID)).thenReturn(Optional.of(existing));

        Instant pastDue = Instant.now().minusSeconds(3600);
        UpdateProjectTaskRequest req =
                new UpdateProjectTaskRequest(null, null, null, null, null, pastDue, null);

        assertThatThrownBy(() -> service.updateTask(PROJECT_ID, TASK_ID, USER_ID, req))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(
                        ex -> {
                            ResponseStatusException rse = (ResponseStatusException) ex;
                            assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                            assertThat(rse.getReason()).isEqualTo("Due date cannot be in the past");
                        });

        verify(projectTaskRepository, never()).save(any());
        verify(projectTaskCacheService, never()).evictProjectTasks(any());
        verifyNoInteractions(projectEvents);
    }

    @Test
    void updateTask_whenEditingOtherFieldsOnAlreadyOverdueTask_succeeds() {
        Instant overdueDate = Instant.now().minusSeconds(86400);
        ProjectTask existing = existingTask(PROJECT_ID, null, overdueDate);
        when(projectTaskRepository.findById(TASK_ID)).thenReturn(Optional.of(existing));
        when(projectTaskRepository.save(any(ProjectTask.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UpdateProjectTaskRequest req =
                new UpdateProjectTaskRequest(
                        "Updated title",
                        "Updated desc",
                        ProjectTaskStatus.DOING,
                        null,
                        null,
                        overdueDate,
                        null);

        ProjectTaskResponse response = service.updateTask(PROJECT_ID, TASK_ID, USER_ID, req);

        assertThat(response.title()).isEqualTo("Updated title");
        assertThat(response.status()).isEqualTo(ProjectTaskStatus.DOING);
        assertThat(response.dueDate()).isEqualTo(overdueDate);
        verify(projectTaskRepository).save(existing);
        verify(projectTaskCacheService).evictProjectTasks(PROJECT_ID);
        verify(projectEvents).tasksChanged(PROJECT_ID, USER_ID);
    }

    // --- Delete task ---

    @Test
    void deleteTask_whenOwnedByProject_deletesAndEvictsCache() {
        ProjectTask existing = existingTask(PROJECT_ID, null, null);
        when(projectTaskRepository.findById(TASK_ID)).thenReturn(Optional.of(existing));

        service.deleteTask(PROJECT_ID, TASK_ID, USER_ID);

        verify(projectTaskRepository).delete(existing);
        verify(projectTaskCacheService).evictProjectTasks(PROJECT_ID);
        verify(projectEvents).tasksChanged(PROJECT_ID, USER_ID);
    }

    @Test
    void deleteTask_whenMissingOrCrossProject_throwsNotFound() {
        when(projectTaskRepository.findById(TASK_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.deleteTask(PROJECT_ID, TASK_ID, USER_ID))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        when(projectTaskRepository.findById(TASK_ID))
                .thenReturn(Optional.of(existingTask(OTHER_PROJECT_ID, null, null)));
        assertThatThrownBy(() -> service.deleteTask(PROJECT_ID, TASK_ID, USER_ID))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        verify(projectTaskRepository, never()).delete(any());
        verify(projectTaskCacheService, never()).evictProjectTasks(any());
        verifyNoInteractions(projectEvents);
    }

    // --- Helpers ---

    private ProjectTask existingTask(UUID projectId, UUID assigneeId, Instant dueDate) {
        ProjectTask task = new ProjectTask();
        task.setId(TASK_ID);
        task.setProjectId(projectId);
        task.setTitle("Existing");
        task.setStatus(ProjectTaskStatus.TODO);
        task.setAssigneeId(assigneeId);
        task.setDueDate(dueDate);
        task.setCreatedBy(USER_ID);
        task.setCreatedAt(Instant.now());
        task.setUpdatedAt(Instant.now());
        return task;
    }

    private ProjectTaskResponse taskDto(ProjectTaskStatus status, UUID assigneeId) {
        return new ProjectTaskResponse(
                UUID.randomUUID(),
                PROJECT_ID,
                "Task",
                null,
                status,
                assigneeId,
                assigneeId != null ? "user" : null,
                null,
                USER_ID,
                Instant.now(),
                Instant.now());
    }

    private ProjectMember member(UUID userId, ProjectMemberStatus status) {
        ProjectMember m = new ProjectMember();
        m.setId(new ProjectMemberId(PROJECT_ID, userId));
        m.setRole(ProjectMemberRole.MEMBER);
        m.setStatus(status);
        return m;
    }

    private ApplicationUserEntity userEntity(UUID id, String username) {
        ApplicationUserEntity entity = new ApplicationUserEntity() {};
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "username", username);
        return entity;
    }
}
