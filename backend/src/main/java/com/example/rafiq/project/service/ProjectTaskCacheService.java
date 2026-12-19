package com.example.rafiq.project.service;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.project.dto.ProjectAssigneeDto;
import com.example.rafiq.project.dto.ProjectTaskResponse;
import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.entity.ProjectTask;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.repository.ProjectTaskRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectTaskCacheService {

    private final ProjectTaskRepository projectTaskRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ApplicationUserRepository applicationUserRepository;

    public ProjectTaskCacheService(
            ProjectTaskRepository projectTaskRepository,
            ProjectMemberRepository projectMemberRepository,
            ApplicationUserRepository applicationUserRepository) {
        this.projectTaskRepository = projectTaskRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.applicationUserRepository = applicationUserRepository;
    }

    @Cacheable(value = "projectTasks", key = "#projectId", sync = true)
    @Transactional(readOnly = true)
    public List<ProjectTaskResponse> getAllTasksForProject(UUID projectId) {
        List<ProjectTask> tasks = projectTaskRepository.findByProjectId(projectId);
        if (tasks.isEmpty()) {
            return List.of();
        }

        Set<UUID> assigneeIds =
                tasks.stream()
                        .map(ProjectTask::getAssigneeId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());

        Map<UUID, String> usernamesById =
                assigneeIds.isEmpty()
                        ? Map.of()
                        : applicationUserRepository.findAllById(assigneeIds).stream()
                                .collect(
                                        Collectors.toMap(
                                                ApplicationUserEntity::getId,
                                                ApplicationUserEntity::getUsername,
                                                (a, b) -> a));

        return tasks.stream()
                .sorted(Comparator.comparing(ProjectTask::getCreatedAt).reversed())
                .map(
                        task ->
                                new ProjectTaskResponse(
                                        task.getId(),
                                        task.getProjectId(),
                                        task.getTitle(),
                                        task.getDescription(),
                                        task.getStatus(),
                                        task.getAssigneeId(),
                                        task.getAssigneeId() != null
                                                ? usernamesById.get(task.getAssigneeId())
                                                : null,
                                        task.getDueDate(),
                                        task.getCreatedBy(),
                                        task.getCreatedAt(),
                                        task.getUpdatedAt()))
                .toList();
    }

    @Cacheable(value = "projectAssignees", key = "#projectId", sync = true)
    @Transactional(readOnly = true)
    public List<ProjectAssigneeDto> getAcceptedAssignees(UUID projectId) {
        List<ProjectMember> members =
                projectMemberRepository.findByIdProjectIdAndStatus(
                        projectId, ProjectMemberStatus.ACCEPTED);
        if (members.isEmpty()) {
            return List.of();
        }

        Set<UUID> userIds =
                members.stream()
                        .map(m -> m.getId().getUserId())
                        .collect(Collectors.toSet());

        return applicationUserRepository.findAllById(userIds).stream()
                .map(user -> new ProjectAssigneeDto(user.getId(), user.getUsername()))
                .sorted(Comparator.comparing(ProjectAssigneeDto::username, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @CacheEvict(value = "projectTasks", key = "#projectId")
    public void evictProjectTasks(UUID projectId) {
        // Handled by @CacheEvict
    }
}
