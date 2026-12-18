package com.example.rafiq.admin.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class AdminDtos {
  private AdminDtos() {}

  public record Items<T>(List<T> items) {}

  public record OverviewMetrics(
      int totalUsers,
      int adminCount,
      int mfaEnabledUsers,
      int totalCourses,
      int activeCourses,
      int pendingEnrollmentRequests,
      int totalResources,
      int unreleasedResources,
      int cachedPdfCount,
      long cachedPdfBytes,
      int openChatReports,
      int activeChatMutes,
      int lockedChatRooms,
      int studyMinutesLast7Days) {}

  public record AdminOverview(
      OverviewMetrics metrics, List<AuditLogEntry> recentAuditLogs) {}

  public record AdminUserItem(
      UUID id,
      String username,
      String email,
      List<String> roleCodes,
      boolean hasPassword,
      boolean hasGoogle,
      String mfaStatus,
      int enrolledCoursesCount,
      OffsetDateTime createdAt) {}

  public record UpdateUserRolesRequest(List<String> roleCodes, String reason) {}

  public record ClassLeaderSummary(UUID userId, String username, String role) {}

  public record AdminClassItem(
      UUID id,
      String name,
      String code,
      String description,
      String lecturerName,
      String teachingAssistants,
      String semester,
      String academicYear,
      Integer academicLevel,
      Integer bylawsYear,
      String status,
      int memberCount,
      int pendingRequestsCount,
      int resourceCount,
      int scheduleCount,
      int eventCount,
      List<ClassLeaderSummary> leaders,
      OffsetDateTime createdAt) {}

  public record CreateClassRequest(
      String name,
      String code,
      String description,
      String lecturerName,
      String teachingAssistants,
      String semester,
      String academicYear,
      Integer academicLevel,
      Integer bylawsYear,
      String status) {}

  public record UpdateClassRequest(
      String name,
      String code,
      String description,
      String lecturerName,
      String teachingAssistants,
      String semester,
      String academicYear,
      Integer academicLevel,
      Integer bylawsYear,
      String status) {}

  public record AssignClassRoleRequest(UUID userId, String classRole, String reason) {}

  public record AdminEnrollmentRequestItem(
      UUID id,
      UUID courseId,
      String courseName,
      String courseCode,
      UUID userId,
      String username,
      String email,
      String status,
      String note,
      String rejectionReason,
      OffsetDateTime createdAt,
      OffsetDateTime reviewedAt) {}

  public record ReviewEnrollmentRequest(String decision, String rejectionReason) {}

  public record AdminResourceItem(
      UUID id,
      UUID courseId,
      String courseName,
      String courseCode,
      String kind,
      String title,
      String resourceUrl,
      boolean released,
      boolean cached,
      Long cachedBytes,
      OffsetDateTime cachedAt,
      OffsetDateTime createdAt) {}

  public record SetResourceReleaseRequest(Boolean released, String reason) {}

  public record OpenChatReportItem(
      UUID id,
      UUID messageId,
      UUID roomId,
      UUID classId,
      String courseName,
      String roomType,
      String messageBody,
      String messageStatus,
      UUID messageAuthorId,
      String messageAuthorUsername,
      UUID reporterId,
      String reporterUsername,
      String reason,
      String note,
      String status,
      OffsetDateTime createdAt) {}

  public record LockedRoomItem(
      UUID id, UUID classId, String courseName, String roomType, OffsetDateTime createdAt) {}

  public record ActiveMuteItem(
      UUID id,
      UUID classId,
      String courseName,
      UUID userId,
      String username,
      String mutedByUsername,
      String reason,
      OffsetDateTime expiresAt,
      OffsetDateTime createdAt) {}

  public record ModerationSnapshot(
      List<OpenChatReportItem> openReports,
      List<LockedRoomItem> lockedRooms,
      List<ActiveMuteItem> activeMutes) {}

  public record ResolveReportRequest(String status, Boolean deleteMessage, String reason) {}

  public record SetRoomLockRequest(Boolean locked, String reason) {}

  public record AuditLogEntry(
      UUID id,
      UUID actorId,
      String actorUsername,
      String action,
      String targetType,
      UUID targetId,
      String summary,
      String reason,
      OffsetDateTime createdAt) {}
}
