package com.example.rafiq.project.dto;

import com.example.rafiq.project.enums.ProjectMemberRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InviteProjectMemberRequest(
    @NotBlank @Size(max = 30) String username, @NotNull ProjectMemberRole role) {

  public InviteProjectMemberRequest {
    if (username != null) {
      username = username.strip();
      if (username.startsWith("@")) {
        username = username.substring(1);
      }
    }
  }
}
