package com.example.rafiq.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record CreateProjectRequest(
    @NotBlank @Size(max = 255) String title, String description, UUID courseId, Instant dueDate) {

  public CreateProjectRequest {
    if (title != null) {
      title = title.strip();
    }
  }
}
