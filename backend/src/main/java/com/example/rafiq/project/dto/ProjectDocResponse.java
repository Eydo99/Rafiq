package com.example.rafiq.project.dto;

import com.example.rafiq.project.enums.ProjectDocTag;
import com.example.rafiq.project.enums.ProjectDocType;
import java.time.Instant;
import java.util.UUID;

public record ProjectDocResponse(
    UUID id,
    String title,
    ProjectDocType docType,
    ProjectDocTag tag,
    String originalFileName,
    String contentType,
    Long fileSizeBytes,
    UUID uploadedBy,
    String uploadedByUsername,
    String externalUrl,
    Instant createdAt,
    boolean canDelete) {}
