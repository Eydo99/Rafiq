package com.example.rafiq.classes.service;

import com.example.rafiq.classes.api.ClassWorkspaceDtos.*;
import com.example.rafiq.classes.persistence.ClassWorkspaceQueries;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ClassWorkspaceService {
  private final ClassWorkspaceQueries queries;

  public ClassWorkspaceService(ClassWorkspaceQueries queries) {
    this.queries = queries;
  }

  @Transactional(readOnly = true)
  public Items<ClassCard> listClasses(UUID student) {
    return new Items<>(queries.enrolledCourses(student));
  }

  @Transactional(readOnly = true)
  public ClassDetail getClassDetail(UUID student, UUID courseId) {
    var record =
        queries
            .enrolledCourse(student, courseId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
    return new ClassDetail(
        record.card(),
        record.createdAt(),
        queries.admins(courseId),
        queries.announcements(courseId),
        queries.recentActivity(courseId),
        queries.upcomingEvents(student, courseId));
  }

  @Transactional
  public PinClassResponse setPinned(UUID student, UUID courseId, Boolean pinned) {
    if (pinned == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Specify whether the class is pinned");
    }
    if (!queries.setPinned(student, courseId, pinned)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found");
    }
    return new PinClassResponse(courseId, pinned);
  }
}
