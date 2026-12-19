package com.example.rafiq.classes.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class ClassWorkspaceDtos {
  private ClassWorkspaceDtos() {}

  public record Items<T>(List<T> items) {}

  public record ClassUpdate(
      String id,
      String kind,
      String title,
      String detail,
      boolean isImportant,
      OffsetDateTime occurredAt) {}

  public record UpcomingEvent(
      UUID id,
      String kind,
      String title,
      OffsetDateTime dueAt,
      String resourceUrl,
      String submissionUrl,
      String submissionStatus) {}

  public record ClassCard(
      UUID id,
      String name,
      String code,
      Short academicLevel,
      Short bylawsYear,
      String semester,
      String academicYear,
      String status,
      String description,
      String lecturerName,
      List<String> teachingAssistants,
      Short groupNumber,
      boolean isPinned,
      int resourceCount,
      ClassUpdate latestUpdate,
      UpcomingEvent nextDeadline) {}

  public record ClassAdmin(UUID userId, String username, String roleLabel) {}

  public record ClassAnnouncement(
      UUID id,
      String title,
      String body,
      boolean isImportant,
      String authorName,
      OffsetDateTime createdAt) {}

  public record ClassActivity(
      String id,
      UUID resourceId,
      String kind,
      String title,
      String change,
      String resourceUrl,
      OffsetDateTime occurredAt) {}

  public record ClassDetail(
      ClassCard course,
      OffsetDateTime createdAt,
      List<ClassAdmin> admins,
      List<ClassAnnouncement> announcements,
      List<ClassActivity> recentActivity,
      List<UpcomingEvent> upcomingEvents) {}

  public record PinClassRequest(Boolean pinned) {}

  public record PinClassResponse(UUID courseId, boolean isPinned) {}

  public record CourseCatalogItem(
      UUID id,
      String name,
      String code,
      Short academicLevel,
      Short bylawsYear,
      String semester,
      String academicYear,
      String status,
      String description,
      String lecturerName,
      List<String> teachingAssistants,
      int resourceCount,
      String enrollmentStatus,
      UUID requestId,
      OffsetDateTime requestedAt,
      String rejectionReason) {}

  public record CreateEnrollmentRequest(String note) {}

  public record EnrollmentRequestItem(
      UUID id,
      UUID courseId,
      String courseName,
      String courseCode,
      String status,
      String note,
      String rejectionReason,
      OffsetDateTime createdAt) {}

  public record PendingEnrollmentRequest(
      UUID id,
      UUID courseId,
      String courseName,
      String courseCode,
      UUID userId,
      String username,
      String status,
      String note,
      OffsetDateTime createdAt) {}

  public record PendingEnrollmentRequestsResponse(
      boolean canManage, List<PendingEnrollmentRequest> items) {}

  public record ReviewEnrollmentRequest(String decision, String rejectionReason) {}

  public record ClassMember(UUID userId, String username, String classRole) {}

  public record ClassMembersResponse(
      boolean canManage, boolean canManagePeople, List<ClassMember> items) {}

  public record AddClassMemberRequest(UUID userId) {}

  public record ClassMemberRoleRequest(String classRole) {}
}
