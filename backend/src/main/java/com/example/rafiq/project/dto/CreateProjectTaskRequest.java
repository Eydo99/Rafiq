package com.example.rafiq.project.dto;

import com.example.rafiq.project.enums.ProjectTaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record CreateProjectTaskRequest(
        @NotBlank @Size(max = 255) String title,
        String description,
        ProjectTaskStatus status,
        UUID assigneeId,
        Instant dueDate) {}
