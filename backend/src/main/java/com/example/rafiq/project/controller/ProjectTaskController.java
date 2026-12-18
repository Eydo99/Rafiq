package com.example.rafiq.project.controller;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.project.dto.CreateProjectTaskRequest;
import com.example.rafiq.project.dto.ProjectAssigneeDto;
import com.example.rafiq.project.dto.ProjectTaskResponse;
import com.example.rafiq.project.dto.UpdateProjectTaskRequest;
import com.example.rafiq.project.enums.ProjectTaskStatus;
import com.example.rafiq.project.service.ProjectTaskService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/tasks")
public class ProjectTaskController {

    private final ProjectTaskService projectTaskService;

    public ProjectTaskController(ProjectTaskService projectTaskService) {
        this.projectTaskService = projectTaskService;
    }

    @GetMapping
    public ResponseEntity<List<ProjectTaskResponse>> listTasks(
            @PathVariable UUID projectId,
            @RequestParam(required = false) ProjectTaskStatus status,
            @RequestParam(required = false) UUID assigneeId,
            @AuthenticationPrincipal AuthenticatedAccount account) {
        return ResponseEntity.ok(
                projectTaskService.listTasks(projectId, userId(account), status, assigneeId));
    }

    @GetMapping("/assignees")
    public ResponseEntity<List<ProjectAssigneeDto>> listAssignees(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal AuthenticatedAccount account) {
        return ResponseEntity.ok(projectTaskService.listAssignees(projectId, userId(account)));
    }

    @PostMapping
    public ResponseEntity<ProjectTaskResponse> createTask(
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateProjectTaskRequest request,
            @AuthenticationPrincipal AuthenticatedAccount account) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(projectTaskService.createTask(projectId, userId(account), request));
    }

    @PatchMapping("/{taskId}")
    public ResponseEntity<ProjectTaskResponse> updateTask(
            @PathVariable UUID projectId,
            @PathVariable UUID taskId,
            @Valid @RequestBody UpdateProjectTaskRequest request,
            @AuthenticationPrincipal AuthenticatedAccount account) {
        return ResponseEntity.ok(
                projectTaskService.updateTask(projectId, taskId, userId(account), request));
    }

    @DeleteMapping("/{taskId}")
    public ResponseEntity<Void> deleteTask(
            @PathVariable UUID projectId,
            @PathVariable UUID taskId,
            @AuthenticationPrincipal AuthenticatedAccount account) {
        projectTaskService.deleteTask(projectId, taskId, userId(account));
        return ResponseEntity.noContent().build();
    }

    private static UUID userId(AuthenticatedAccount account) {
        if (account == null || account.userId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return account.userId();
    }
}
