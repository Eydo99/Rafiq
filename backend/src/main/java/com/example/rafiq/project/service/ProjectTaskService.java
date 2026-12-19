package com.example.rafiq.project.service;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.project.dto.CreateProjectTaskRequest;
import com.example.rafiq.project.dto.ProjectAssigneeDto;
import com.example.rafiq.project.dto.ProjectTaskResponse;
import com.example.rafiq.project.dto.UpdateProjectTaskRequest;
import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.entity.ProjectTask;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.enums.ProjectTaskStatus;
import com.example.rafiq.project.event.ProjectEvents;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.repository.ProjectTaskRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProjectTaskService {

    private final ProjectAccessService projectAccessService;
    private final ProjectTaskRepository projectTaskRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ApplicationUserRepository applicationUserRepository;
    private final ProjectTaskCacheService projectTaskCacheService;
    private final ProjectEvents projectEvents;

    public ProjectTaskService(
            ProjectAccessService projectAccessService,
            ProjectTaskRepository projectTaskRepository,
            ProjectMemberRepository projectMemberRepository,
            ApplicationUserRepository applicationUserRepository,
            ProjectTaskCacheService projectTaskCacheService,
            ProjectEvents projectEvents) {
        this.projectAccessService = projectAccessService;
        this.projectTaskRepository = projectTaskRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.applicationUserRepository = applicationUserRepository;
        this.projectTaskCacheService = projectTaskCacheService;
        this.projectEvents = projectEvents;
    }

    public List<ProjectTaskResponse> listTasks(
            UUID projectId, UUID currentUserId, ProjectTaskStatus status, UUID assigneeId) {
        projectAccessService.requireMember(projectId, currentUserId);
        return projectTaskCacheService.getAllTasksForProject(projectId).stream()
                .filter(task -> status == null || task.status() == status)
                .filter(task -> assigneeId == null || assigneeId.equals(task.assigneeId()))
                .toList();
    }

    public List<ProjectAssigneeDto> listAssignees(UUID projectId, UUID currentUserId) {
        projectAccessService.requireMember(projectId, currentUserId);
        return projectTaskCacheService.getAcceptedAssignees(projectId);
    }

    @Transactional
    public ProjectTaskResponse createTask(
            UUID projectId, UUID currentUserId, CreateProjectTaskRequest request) {
        projectAccessService.requireMember(projectId, currentUserId);

        if (request.assigneeId() != null) {
            validateAcceptedAssignee(projectId, request.assigneeId());
        }

        Instant now = Instant.now();
        if (request.dueDate() != null && request.dueDate().isBefore(now)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Due date cannot be in the past");
        }
        ProjectTask task = new ProjectTask();
        task.setProjectId(projectId);
        task.setTitle(request.title().trim());
        task.setDescription(request.description());
        task.setStatus(request.status() != null ? request.status() : ProjectTaskStatus.TODO);
        task.setAssigneeId(request.assigneeId());
        task.setDueDate(request.dueDate());
        task.setCreatedBy(currentUserId);
        task.setCreatedAt(now);
        task.setUpdatedAt(now);

        ProjectTask saved = projectTaskRepository.save(task);
        projectTaskCacheService.evictProjectTasks(projectId);
        projectEvents.tasksChanged(projectId, currentUserId);
        return toResponse(saved);
    }

    @Transactional
    public ProjectTaskResponse updateTask(
            UUID projectId, UUID taskId, UUID currentUserId, UpdateProjectTaskRequest request) {
        projectAccessService.requireMember(projectId, currentUserId);

        ProjectTask task =
                projectTaskRepository
                        .findById(taskId)
                        .filter(t -> t.getProjectId().equals(projectId))
                        .orElseThrow(
                                () ->
                                        new ResponseStatusException(
                                                HttpStatus.NOT_FOUND, "Task not found"));

        if (request.title() != null) {
            if (request.title().isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Task title cannot be blank");
            }
            task.setTitle(request.title().trim());
        }
        if (request.description() != null) {
            task.setDescription(request.description());
        }
        if (request.status() != null) {
            task.setStatus(request.status());
        }
        if (Boolean.TRUE.equals(request.clearAssignee())) {
            task.setAssigneeId(null);
        } else if (request.assigneeId() != null) {
            validateAcceptedAssignee(projectId, request.assigneeId());
            task.setAssigneeId(request.assigneeId());
        }
        if (Boolean.TRUE.equals(request.clearDueDate())) {
            task.setDueDate(null);
        } else if (request.dueDate() != null) {
            if (!request.dueDate().equals(task.getDueDate())
                    && request.dueDate().isBefore(Instant.now())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Due date cannot be in the past");
            }
            task.setDueDate(request.dueDate());
        }

        task.setUpdatedAt(Instant.now());
        ProjectTask saved = projectTaskRepository.save(task);
        projectTaskCacheService.evictProjectTasks(projectId);
        projectEvents.tasksChanged(projectId, currentUserId);
        return toResponse(saved);
    }

    @Transactional
    public void deleteTask(UUID projectId, UUID taskId, UUID currentUserId) {
        projectAccessService.requireMember(projectId, currentUserId);

        ProjectTask task =
                projectTaskRepository
                        .findById(taskId)
                        .filter(t -> t.getProjectId().equals(projectId))
                        .orElseThrow(
                                () ->
                                        new ResponseStatusException(
                                                HttpStatus.NOT_FOUND, "Task not found"));

        projectTaskRepository.delete(task);
        projectTaskCacheService.evictProjectTasks(projectId);
        projectEvents.tasksChanged(projectId, currentUserId);
    }

    private void validateAcceptedAssignee(UUID projectId, UUID assigneeId) {
        ProjectMember member =
                projectMemberRepository
                        .findByIdProjectIdAndIdUserId(projectId, assigneeId)
                        .orElseThrow(
                                () ->
                                        new ResponseStatusException(
                                                HttpStatus.BAD_REQUEST,
                                                "Assignee must be an accepted member of the project"));
        if (member.getStatus() != ProjectMemberStatus.ACCEPTED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Assignee must be an accepted member of the project");
        }
    }

    private ProjectTaskResponse toResponse(ProjectTask task) {
        String assigneeUsername =
                task.getAssigneeId() == null
                        ? null
                        : applicationUserRepository
                                .findById(task.getAssigneeId())
                                .map(ApplicationUserEntity::getUsername)
                                .orElse(null);

        return new ProjectTaskResponse(
                task.getId(),
                task.getProjectId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getAssigneeId(),
                assigneeUsername,
                task.getDueDate(),
                task.getCreatedBy(),
                task.getCreatedAt(),
                task.getUpdatedAt());
    }
}
