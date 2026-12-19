package com.example.rafiq.project.dto;

import com.example.rafiq.project.enums.ProjectMemberRole;
import java.util.UUID;

public record PendingProjectInvitation(
    UUID projectId,
    String projectTitle,
    String courseCode,
    String invitedByUsername,
    ProjectMemberRole role) {}
