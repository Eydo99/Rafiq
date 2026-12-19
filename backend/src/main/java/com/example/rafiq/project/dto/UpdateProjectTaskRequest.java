package com.example.rafiq.project.dto;

import com.example.rafiq.project.enums.ProjectTaskStatus;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record UpdateProjectTaskRequest(
        @Size(max = 255) String title,
        String description,
        ProjectTaskStatus status,
        UUID assigneeId,
        Boolean clearAssignee,
        Instant dueDate,
        Boolean clearDueDate) {}
