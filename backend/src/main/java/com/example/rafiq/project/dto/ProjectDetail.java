package com.example.rafiq.project.dto;

import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.enums.ProjectStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProjectDetail(
    UUID id,
    String title,
    String description,
    UUID courseId,
    String courseCode,
    ProjectStatus status,
    Instant dueDate,
    ProjectMemberRole viewerRole,
    List<Member> members) {

  public record Member(
      UUID userId, String username, ProjectMemberRole role, ProjectMemberStatus status) {}
}
