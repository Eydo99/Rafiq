package com.example.rafiq.project.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record CreateProjectRequest(
    @NotBlank @Size(max = 255) String title,
    String description,
    UUID courseId,
    @FutureOrPresent(message = "Deadline must be in the present or future") Instant dueDate) {

  public CreateProjectRequest {
    if (title != null) {
      title = title.strip();
    }
  }
}
