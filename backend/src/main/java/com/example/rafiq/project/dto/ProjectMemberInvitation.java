package com.example.rafiq.project.dto;

import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import java.time.Instant;
import java.util.UUID;

public record ProjectMemberInvitation(
    UUID projectId,
    UUID userId,
    String username,
    ProjectMemberRole role,
    ProjectMemberStatus status,
    UUID invitedBy,
    Instant invitedAt) {}
