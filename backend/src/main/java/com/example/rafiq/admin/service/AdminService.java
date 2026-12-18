package com.example.rafiq.admin.service;

import com.example.rafiq.admin.api.AdminDtos.*;
import com.example.rafiq.admin.persistence.AdminQueries;
import com.example.rafiq.resources.service.ResourceFileService;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Application service for platform-wide admin governance, security, and moderation. */
@Service
public class AdminService {
  private static final Set<String> SYSTEM_ROLES = Set.of("STUDENT", "ADMIN");
  private static final Set<String> CLASS_ROLES = Set.of("STUDENT", "LEADER", "MODERATOR");
  private static final Set<String> CLASS_STATUSES =
      Set.of("active", "upcoming", "completed", "archived");

  private final AdminQueries queries;
  private final ResourceFileService fileService;

  public AdminService(AdminQueries queries, ResourceFileService fileService) {
    this.queries = queries;
    this.fileService = fileService;
  }

  @Transactional(readOnly = true)
  public AdminOverview overview() {
    return new AdminOverview(queries.overviewMetrics(), queries.listAuditLogs(null, 10));
  }

  @Transactional(readOnly = true)
  public List<AdminUserItem> listUsers(String search, String role, Integer limit) {
    int safeLimit = clampLimit(limit, 50, 200);
    if (role != null && !role.isBlank() && !SYSTEM_ROLES.contains(role.strip().toUpperCase(Locale.ROOT))) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown role filter");
    }
    return queries.listUsers(search, role, safeLimit);
  }

  @Transactional
  public AdminUserItem updateUserRoles(
      UUID actorId, UUID targetUserId, UpdateUserRolesRequest request) {
    if (request == null || request.roleCodes() == null || request.roleCodes().isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "At least one role code is required");
    }
    List<String> normalized =
        request.roleCodes().stream()
            .filter(r -> r != null && !r.isBlank())
            .map(r -> r.strip().toUpperCase(Locale.ROOT))
            .distinct()
            .toList();
    if (normalized.isEmpty() || !SYSTEM_ROLES.containsAll(normalized)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Roles must be STUDENT or ADMIN");
    }

    AdminUserItem target =
        queries
            .findUser(targetUserId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

    boolean currentlyAdmin = target.roleCodes().contains("ADMIN");
    boolean nextAdmin = normalized.contains("ADMIN");
    if (currentlyAdmin && !nextAdmin) {
      if (actorId.equals(targetUserId)) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT, "You cannot remove your own ADMIN role");
      }
      if (queries.countAdmins() <= 1) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT, "At least one ADMIN account must remain");
      }
    }

    queries.replaceUserRoles(targetUserId, normalized);
    String reason = normalizeOptionalText(request.reason(), 500, "Reason is too long");
    queries.recordAudit(
        actorId,
        "UPDATE_USER_ROLES",
        "user",
        targetUserId,
        "Updated roles for @" + target.username() + " to " + String.join(", ", normalized),
        reason);
    return queries
        .findUser(targetUserId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
  }

  @Transactional
  public AdminUserItem resetUserMfa(UUID actorId, UUID targetUserId, String rawReason) {
    if (actorId.equals(targetUserId)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Manage your own MFA from Account Security");
    }
    AdminUserItem target =
        queries
            .findUser(targetUserId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    if (!queries.resetUserMfa(targetUserId)) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "No MFA configuration found for this user");
    }
    String reason = normalizeOptionalText(rawReason, 500, "Reason is too long");
    queries.recordAudit(
        actorId,
        "RESET_USER_MFA",
        "user",
        targetUserId,
        "Reset TOTP authenticator for @" + target.username(),
        reason);
    return queries
        .findUser(targetUserId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
  }

  @Transactional(readOnly = true)
  public List<AdminClassItem> listClasses(String search, String status, String semester) {
    if (status != null && !status.isBlank() && !CLASS_STATUSES.contains(status.strip().toLowerCase(Locale.ROOT))) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown class status filter");
    }
    String semesterFilter =
        normalizeOptionalText(semester, 40, "Semester filter is too long");
    return queries.listClasses(search, status, semesterFilter);
  }

  @Transactional
  public AdminClassItem createClass(UUID actorId, CreateClassRequest request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Class details are required");
    }
    String name = normalizeRequiredText(request.name(), 200, "Class name is required");
    String code = normalizeCode(request.code());
    String description = normalizeOptionalText(request.description(), 4000, "Description is too long");
    String lecturerName =
        normalizeOptionalText(request.lecturerName(), 150, "Lecturer name is too long");
    String teachingAssistants =
        normalizeOptionalText(request.teachingAssistants(), 2000, "Teaching assistants text is too long");
    String semester = normalizeOptionalText(request.semester(), 40, "Semester is too long");
    String academicYear =
        normalizeOptionalText(request.academicYear(), 20, "Academic year is too long");
    validateOptionalRange(request.academicLevel(), 1, 10, "Academic level must be 1 to 10");
    validateOptionalRange(request.bylawsYear(), 1900, 2100, "Bylaws year is out of range");
    String status = normalizeClassStatus(request.status(), "active");

    UUID id =
        queries.insertClass(
            name,
            code,
            description,
            lecturerName,
            teachingAssistants,
            semester,
            academicYear,
            request.academicLevel(),
            request.bylawsYear(),
            status);
    queries.recordAudit(
        actorId,
        "CREATE_CLASS",
        "course",
        id,
        "Created class " + name + (code == null ? "" : " (" + code + ")"),
        null);
    return queries
        .findClass(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
  }

  @Transactional
  public AdminClassItem updateClass(UUID actorId, UUID courseId, UpdateClassRequest request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Class details are required");
    }
    AdminClassItem existing =
        queries
            .findClass(courseId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
    String name =
        request.name() == null
            ? existing.name()
            : normalizeRequiredText(request.name(), 200, "Class name is required");
    String code = request.code() == null ? existing.code() : normalizeCode(request.code());
    String description =
        request.description() == null
            ? existing.description()
            : normalizeOptionalText(request.description(), 4000, "Description is too long");
    String lecturerName =
        request.lecturerName() == null
            ? existing.lecturerName()
            : normalizeOptionalText(request.lecturerName(), 150, "Lecturer name is too long");
    String teachingAssistants =
        request.teachingAssistants() == null
            ? existing.teachingAssistants()
            : normalizeOptionalText(
                request.teachingAssistants(), 2000, "Teaching assistants text is too long");
    String semester =
        request.semester() == null
            ? existing.semester()
            : normalizeOptionalText(request.semester(), 40, "Semester is too long");
    String academicYear =
        request.academicYear() == null
            ? existing.academicYear()
            : normalizeOptionalText(request.academicYear(), 20, "Academic year is too long");
    Integer academicLevel =
        request.academicLevel() == null ? existing.academicLevel() : request.academicLevel();
    Integer bylawsYear =
        request.bylawsYear() == null ? existing.bylawsYear() : request.bylawsYear();
    validateOptionalRange(academicLevel, 1, 10, "Academic level must be 1 to 10");
    validateOptionalRange(bylawsYear, 1900, 2100, "Bylaws year is out of range");
    String status =
        request.status() == null
            ? existing.status()
            : normalizeClassStatus(request.status(), existing.status());

    queries.updateClass(
        courseId,
        name,
        code,
        description,
        lecturerName,
        teachingAssistants,
        semester,
        academicYear,
        academicLevel,
        bylawsYear,
        status);
    queries.recordAudit(
        actorId,
        "UPDATE_CLASS",
        "course",
        courseId,
        "Updated class " + name + " (status: " + status + ")",
        null);
    return queries
        .findClass(courseId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
  }

  @Transactional
  public AdminClassItem assignClassRole(
      UUID actorId, UUID courseId, AssignClassRoleRequest request) {
    if (request == null || request.userId() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User id is required");
    }
    String classRole =
        request.classRole() == null
            ? "LEADER"
            : request.classRole().strip().toUpperCase(Locale.ROOT);
    if (!CLASS_ROLES.contains(classRole)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Class role must be LEADER, MODERATOR, or STUDENT");
    }
    AdminClassItem course =
        queries
            .findClass(courseId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
    AdminUserItem user =
        queries
            .findUser(request.userId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

    queries.assignClassRole(courseId, request.userId(), classRole);
    String reason = normalizeOptionalText(request.reason(), 500, "Reason is too long");
    queries.recordAudit(
        actorId,
        "ASSIGN_CLASS_ROLE",
        "course",
        courseId,
        "Set @" + user.username() + " to " + classRole + " in " + course.name(),
        reason);
    return queries
        .findClass(courseId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
  }

  @Transactional(readOnly = true)
  public List<AdminEnrollmentRequestItem> listEnrollmentRequests(String status) {
    if (status != null
        && !status.isBlank()
        && !Set.of("pending", "approved", "rejected")
            .contains(status.strip().toLowerCase(Locale.ROOT))) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown request status filter");
    }
    return queries.listEnrollmentRequests(status);
  }

  @Transactional
  public AdminEnrollmentRequestItem reviewEnrollmentRequest(
      UUID actorId, UUID requestId, ReviewEnrollmentRequest request) {
    String decision =
        request == null || request.decision() == null
            ? ""
            : request.decision().strip().toLowerCase(Locale.ROOT);
    if (!"approved".equals(decision) && !"rejected".equals(decision)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Decision must be approved or rejected");
    }
    AdminEnrollmentRequestItem target =
        queries
            .findEnrollmentRequest(requestId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Enrollment request not found"));
    if (!"pending".equals(target.status())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Enrollment request has already been reviewed");
    }
    String rejectionReason =
        "rejected".equals(decision)
            ? normalizeOptionalText(
                request.rejectionReason(), 300, "Rejection reason must be 300 characters or fewer")
            : null;
    queries.reviewEnrollmentRequest(
        requestId, target.courseId(), target.userId(), actorId, decision, rejectionReason);
    queries.recordAudit(
        actorId,
        "approved".equals(decision) ? "APPROVE_ENROLLMENT" : "REJECT_ENROLLMENT",
        "enrollment_request",
        requestId,
        ("approved".equals(decision) ? "Approved" : "Rejected")
            + " @"
            + target.username()
            + " for "
            + target.courseName(),
        rejectionReason);
    return queries
        .findEnrollmentRequest(requestId)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Enrollment request not found"));
  }

  @Transactional(readOnly = true)
  public List<AdminResourceItem> listResources(String search, UUID courseId, boolean cachedOnly) {
    return queries.listResources(search, courseId, cachedOnly);
  }

  @Transactional
  public AdminResourceItem setResourceRelease(
      UUID actorId, UUID resourceId, SetResourceReleaseRequest request) {
    if (request == null || request.released() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Released flag is required");
    }
    AdminResourceItem existing =
        queries
            .findResource(resourceId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resource not found"));
    queries.setResourceReleased(resourceId, request.released());
    String reason = normalizeOptionalText(request.reason(), 500, "Reason is too long");
    queries.recordAudit(
        actorId,
        "SET_RESOURCE_RELEASE",
        "resource",
        resourceId,
        (request.released() ? "Released" : "Unpublished") + " resource \"" + existing.title() + "\"",
        reason);
    return queries
        .findResource(resourceId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resource not found"));
  }

  @Transactional
  public void evictResourceCache(UUID actorId, UUID resourceId, String rawReason) {
    AdminResourceItem existing =
        queries
            .findResource(resourceId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resource not found"));
    if (!fileService.evictCache(resourceId)) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "No cached PDF found for this resource");
    }
    String reason = normalizeOptionalText(rawReason, 500, "Reason is too long");
    queries.recordAudit(
        actorId,
        "PURGE_RESOURCE_CACHE",
        "resource",
        resourceId,
        "Purged cached PDF for \"" + existing.title() + "\"",
        reason);
  }

  @Transactional(readOnly = true)
  public ModerationSnapshot moderation() {
    return new ModerationSnapshot(
        queries.listOpenReports(), queries.listLockedRooms(), queries.listActiveMutes());
  }

  @Transactional
  public void resolveReport(UUID actorId, UUID reportId, ResolveReportRequest request) {
    String nextStatus =
        request == null || request.status() == null
            ? ""
            : request.status().strip().toUpperCase(Locale.ROOT);
    if (!"ACTIONED".equals(nextStatus) && !"DISMISSED".equals(nextStatus)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Report status must be ACTIONED or DISMISSED");
    }
    var target =
        queries
            .findReport(reportId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found"));
    if (!"OPEN".equals(target.status())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Report has already been reviewed");
    }
    boolean deleteMessage =
        "ACTIONED".equals(nextStatus) && Boolean.TRUE.equals(request.deleteMessage());
    String reason = normalizeOptionalText(request.reason(), 500, "Reason is too long");
    queries.resolveReport(target, actorId, nextStatus, deleteMessage, reason);
    queries.recordAudit(
        actorId,
        "RESOLVE_CHAT_REPORT",
        "chat_report",
        reportId,
        ("ACTIONED".equals(nextStatus)
                ? (deleteMessage ? "Removed reported message" : "Actioned report")
                : "Dismissed report")
            + " ("
            + target.id()
            + ")",
        reason);
  }

  @Transactional
  public void setRoomLocked(UUID actorId, UUID roomId, SetRoomLockRequest request) {
    if (request == null || request.locked() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Locked flag is required");
    }
    UUID classId =
        queries
            .findRoomClassId(roomId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found"));
    String reason = normalizeOptionalText(request.reason(), 500, "Reason is too long");
    queries.setRoomLocked(roomId, classId, actorId, request.locked(), reason);
    queries.recordAudit(
        actorId,
        request.locked() ? "LOCK_CHAT_ROOM" : "UNLOCK_CHAT_ROOM",
        "chat_room",
        roomId,
        (request.locked() ? "Locked" : "Unlocked") + " chat room " + roomId,
        reason);
  }

  @Transactional
  public void liftMute(UUID actorId, UUID muteId) {
    var target =
        queries
            .findActiveMute(muteId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active mute not found"));
    queries.liftMute(target, actorId);
    queries.recordAudit(
        actorId,
        "LIFT_CHAT_MUTE",
        "chat_mute",
        muteId,
        "Lifted chat mute " + muteId,
        null);
  }

  @Transactional(readOnly = true)
  public List<AuditLogEntry> listAuditLogs(String action, Integer limit) {
    return queries.listAuditLogs(action, clampLimit(limit, 50, 200));
  }

  private static int clampLimit(Integer requested, int fallback, int max) {
    if (requested == null) return fallback;
    if (requested < 1 || requested > max) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Limit must be between 1 and " + max);
    }
    return requested;
  }

  private static String normalizeRequiredText(String raw, int maxLen, String emptyMessage) {
    if (raw == null || raw.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, emptyMessage);
    }
    String trimmed = raw.strip();
    if (trimmed.length() > maxLen) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Text must be " + maxLen + " characters or fewer");
    }
    return trimmed;
  }

  private static String normalizeOptionalText(String raw, int maxLen, String tooLongMessage) {
    if (raw == null) return null;
    String trimmed = raw.strip();
    if (trimmed.isEmpty()) return null;
    if (trimmed.length() > maxLen) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, tooLongMessage);
    }
    return trimmed;
  }

  private static String normalizeCode(String raw) {
    String normalized = normalizeOptionalText(raw, 16, "Course code must be 16 characters or fewer");
    return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
  }

  private static String normalizeClassStatus(String raw, String fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    String normalized = raw.strip().toLowerCase(Locale.ROOT);
    if (!CLASS_STATUSES.contains(normalized)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Status must be active, upcoming, completed, or archived");
    }
    return normalized;
  }

  private static void validateOptionalRange(Integer value, int min, int max, String message) {
    if (value != null && (value < min || value > max)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
  }
}
