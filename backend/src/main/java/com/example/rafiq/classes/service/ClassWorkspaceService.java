package com.example.rafiq.classes.service;

import com.example.rafiq.classes.api.ClassWorkspaceDtos.*;
import com.example.rafiq.classes.persistence.ClassWorkspaceQueries;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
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
  public Items<CourseCatalogItem> listCatalog(UUID student) {
    return new Items<>(queries.courseCatalog(student));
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

  @Transactional
  public EnrollmentRequestItem requestEnrollment(UUID student, UUID courseId, String rawNote) {
    var course =
        queries
            .findCourseTarget(courseId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
    if ("archived".equals(course.status())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Archived classes are not open for enrollment");
    }
    if (queries.isEnrolled(student, courseId)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Already enrolled in this class");
    }
    if (queries.hasPendingEnrollmentRequest(student, courseId)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "An enrollment request for this class is already pending");
    }
    String note = normalizeOptionalText(rawNote, 500, "Note must be 500 characters or fewer");
    try {
      return queries.createEnrollmentRequest(student, course, note);
    } catch (DataIntegrityViolationException duplicate) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "An enrollment request for this class is already pending");
    }
  }

  @Transactional
  public void cancelEnrollmentRequest(UUID student, UUID requestId) {
    if (!queries.cancelPendingEnrollmentRequest(student, requestId)) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "Pending enrollment request not found");
    }
  }

  @Transactional(readOnly = true)
  public PendingEnrollmentRequestsResponse listPendingEnrollmentRequests(
      UUID userId, UUID courseId) {
    boolean canManage =
        courseId == null
            ? queries.canManageAnyCourse(userId)
            : queries.isClassLeader(userId, courseId);
    if (!canManage) {
      return new PendingEnrollmentRequestsResponse(false, java.util.List.of());
    }
    return new PendingEnrollmentRequestsResponse(
        true, queries.pendingEnrollmentRequests(userId, courseId));
  }

  @Transactional(readOnly = true)
  public ClassMembersResponse listClassMembers(UUID actorId, UUID courseId) {
    boolean canManage = queries.canManageCourse(actorId, courseId);
    boolean canManagePeople = queries.isClassLeader(actorId, courseId);
    return new ClassMembersResponse(
        canManage,
        canManagePeople,
        canManage ? queries.classMembers(courseId) : java.util.List.of());
  }

  @Transactional(readOnly = true)
  public ClassMembersResponse searchAvailableStudents(UUID actorId, UUID courseId, String rawQuery) {
    requireClassLeader(actorId, courseId);
    String query = rawQuery == null ? "" : rawQuery.strip();
    if (query.length() < 2) {
      return new ClassMembersResponse(true, true, java.util.List.of());
    }
    return new ClassMembersResponse(
        true, true, queries.searchAvailableStudents(courseId, query));
  }

  @Transactional
  public ClassMembersResponse addClassMember(UUID actorId, UUID courseId, UUID userId) {
    requireClassLeader(actorId, courseId);
    if (userId == null || !queries.userExists(userId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found");
    }
    if (!queries.addClassMember(courseId, userId)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Student is already in this class");
    }
    return listClassMembers(actorId, courseId);
  }

  @Transactional
  public ClassMembersResponse removeClassStudent(UUID actorId, UUID courseId, UUID userId) {
    requireClassLeader(actorId, courseId);
    String role = queries.classMemberRole(courseId, userId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class student not found"));
    if (!"STUDENT".equals(role)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only students can be removed from this class");
    }
    if (!queries.removeClassStudent(courseId, userId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class student not found");
    }
    return listClassMembers(actorId, courseId);
  }

  @Transactional
  public ClassMembersResponse makeClassModerator(UUID actorId, UUID courseId, UUID userId) {
    requireClassLeader(actorId, courseId);
    String role = queries.classMemberRole(courseId, userId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class student not found"));
    if (!"STUDENT".equals(role)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a student can be made a moderator");
    }
    queries.makeClassModerator(courseId, userId);
    return listClassMembers(actorId, courseId);
  }

  @Transactional
  public ClassMembersResponse makeClassStudent(UUID actorId, UUID courseId, UUID userId) {
    requireClassLeader(actorId, courseId);
    String role = queries.classMemberRole(courseId, userId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class student not found"));
    if (!"MODERATOR".equals(role)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a moderator can be changed to a student");
    }
    queries.makeClassStudent(courseId, userId);
    return listClassMembers(actorId, courseId);
  }

  private void requireClassLeader(UUID actorId, UUID courseId) {
    if (!queries.courseExists(courseId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found");
    }
    if (!queries.isClassLeader(actorId, courseId)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the class leader can manage class membership");
    }
  }

  @Transactional
  public PendingEnrollmentRequest reviewEnrollmentRequest(
      UUID reviewerId,
      UUID requestId,
      String rawDecision,
      String rawRejectionReason) {
    String decision = rawDecision == null ? "" : rawDecision.strip();
    if (!"approved".equals(decision) && !"rejected".equals(decision)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Decision must be approved or rejected");
    }
    var target =
        queries
            .findEnrollmentRequest(requestId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Enrollment request not found"));
    if (!queries.isClassLeader(reviewerId, target.courseId())) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Only the class leader can review enrollment requests");
    }
    if (!"pending".equals(target.status())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Enrollment request has already been reviewed");
    }
    String rejectionReason =
        "rejected".equals(decision)
            ? normalizeOptionalText(
                rawRejectionReason, 300, "Rejection reason must be 300 characters or fewer")
            : null;
    if (!queries.markEnrollmentRequestReviewed(requestId, reviewerId, decision, rejectionReason)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Enrollment request has already been reviewed");
    }
    if ("approved".equals(decision)) {
      queries.enrollStudent(target.userId(), target.courseId());
    }
    return new PendingEnrollmentRequest(
        target.id(),
        target.courseId(),
        target.courseName(),
        target.courseCode(),
        target.userId(),
        target.username(),
        decision,
        target.note(),
        target.createdAt());
  }

  private static String normalizeOptionalText(String raw, int maxCodePoints, String message) {
    if (raw == null) return null;
    String trimmed = raw.strip();
    if (trimmed.isEmpty()) return null;
    if (trimmed.codePointCount(0, trimmed.length()) > maxCodePoints) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    return trimmed;
  }
}
