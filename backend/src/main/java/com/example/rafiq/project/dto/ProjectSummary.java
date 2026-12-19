package com.example.rafiq.project.dto;

import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProjectSummary(
    UUID id,
    String title,
    String description,
    UUID courseId,
    ProjectStatus status,
    Instant dueDate,
    long totalTasks,
    long doneTasks,
    long docCount,
    List<Collaborator> collaborators) {

  public record Collaborator(UUID userId, String username, ProjectMemberRole role) {}
}
