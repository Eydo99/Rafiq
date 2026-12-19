package com.example.rafiq.project.dto;

import com.example.rafiq.project.enums.ProjectStatus;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public class UpdateProjectRequest {

  @Size(max = 255)
  @Pattern(regexp = "(?s).*\\S.*", message = "Title must not be blank")
  private String title;

  private String description;
  private UUID courseId;
  private ProjectStatus status;

  @FutureOrPresent(message = "Deadline must be in the present or future")
  private Instant dueDate;

  private boolean descriptionProvided;
  private boolean courseIdProvided;
  private boolean dueDateProvided;

  @JsonSetter(nulls = Nulls.FAIL)
  public void setTitle(String title) {
    this.title = title.strip();
  }

  public void setDescription(String description) {
    this.description = description;
    descriptionProvided = true;
  }

  public void setCourseId(UUID courseId) {
    this.courseId = courseId;
    courseIdProvided = true;
  }

  @JsonSetter(nulls = Nulls.FAIL)
  public void setStatus(ProjectStatus status) {
    this.status = status;
  }

  public void setDueDate(Instant dueDate) {
    this.dueDate = dueDate;
    dueDateProvided = true;
  }

  public String title() {
    return title;
  }

  public String description() {
    return description;
  }

  public UUID courseId() {
    return courseId;
  }

  public ProjectStatus status() {
    return status;
  }

  public Instant dueDate() {
    return dueDate;
  }

  public boolean hasDescription() {
    return descriptionProvided;
  }

  public boolean hasCourseId() {
    return courseIdProvided;
  }

  public boolean hasDueDate() {
    return dueDateProvided;
  }
}
