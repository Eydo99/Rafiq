package com.example.rafiq.project.dto;

import com.example.rafiq.project.enums.ProjectTaskStatus;
import java.time.Instant;
import java.util.UUID;

public record ProjectTaskResponse(
        UUID id,
        UUID projectId,
        String title,
        String description,
        ProjectTaskStatus status,
        UUID assigneeId,
        String assigneeUsername,
        Instant dueDate,
        UUID createdBy,
        Instant createdAt,
        Instant updatedAt) {}
