package com.example.rafiq.admin.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.rafiq.admin.api.AdminDtos.AdminClassItem;
import com.example.rafiq.admin.api.AdminDtos.AdminEnrollmentRequestItem;
import com.example.rafiq.admin.api.AdminDtos.AdminResourceItem;
import com.example.rafiq.admin.api.AdminDtos.AdminUserItem;
import com.example.rafiq.admin.api.AdminDtos.AssignClassRoleRequest;
import com.example.rafiq.admin.api.AdminDtos.CreateClassRequest;
import com.example.rafiq.admin.api.AdminDtos.ResolveReportRequest;
import com.example.rafiq.admin.api.AdminDtos.ReviewEnrollmentRequest;
import com.example.rafiq.admin.api.AdminDtos.SetResourceReleaseRequest;
import com.example.rafiq.admin.api.AdminDtos.UpdateUserRolesRequest;
import com.example.rafiq.admin.persistence.AdminQueries;
import com.example.rafiq.admin.persistence.AdminQueries.ReportTarget;
import com.example.rafiq.resources.service.ResourceFileService;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class AdminServiceTest {
  private AdminQueries queries;
  private ResourceFileService fileService;
  private AdminService service;

  private final UUID actorId = UUID.randomUUID();
  private final UUID targetId = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    queries = mock(AdminQueries.class);
    fileService = mock(ResourceFileService.class);
    service = new AdminService(queries, fileService);
  }

  @Test
  void preventsSelfAdminRemovalAndLastAdminDemotion() {
    when(queries.findUser(actorId)).thenReturn(Optional.of(user(actorId, "admin", List.of("ADMIN"))));
    ResponseStatusException selfErr =
        assertThrows(
            ResponseStatusException.class,
            () ->
                service.updateUserRoles(
                    actorId, actorId, new UpdateUserRolesRequest(List.of("STUDENT"), null)));
    assertEquals(HttpStatus.CONFLICT, selfErr.getStatusCode());

    when(queries.findUser(targetId))
        .thenReturn(Optional.of(user(targetId, "other", List.of("ADMIN"))));
    when(queries.countAdmins()).thenReturn(1);
    ResponseStatusException lastErr =
        assertThrows(
            ResponseStatusException.class,
            () ->
                service.updateUserRoles(
                    actorId, targetId, new UpdateUserRolesRequest(List.of("STUDENT"), null)));
    assertEquals(HttpStatus.CONFLICT, lastErr.getStatusCode());
  }

  @Test
  void updatesUserRolesAndRecordsAudit() {
    when(queries.findUser(targetId))
        .thenReturn(Optional.of(user(targetId, "salma", List.of("STUDENT"))))
        .thenReturn(Optional.of(user(targetId, "salma", List.of("ADMIN", "STUDENT"))));

    AdminUserItem updated =
        service.updateUserRoles(
            actorId,
            targetId,
            new UpdateUserRolesRequest(List.of("student", "admin"), "Promoted"));

    assertEquals(List.of("ADMIN", "STUDENT"), updated.roleCodes());
    verify(queries).replaceUserRoles(targetId, List.of("STUDENT", "ADMIN"));
    verify(queries)
        .recordAudit(
            eq(actorId),
            eq("UPDATE_USER_ROLES"),
            eq("user"),
            eq(targetId),
            any(),
            eq("Promoted"));
  }

  @Test
  void preventsResettingOwnMfa() {
    ResponseStatusException err =
        assertThrows(
            ResponseStatusException.class, () -> service.resetUserMfa(actorId, actorId, null));
    assertEquals(HttpStatus.CONFLICT, err.getStatusCode());
  }

  @Test
  void createsClassAndAssignsLeader() {
    UUID courseId = UUID.randomUUID();
    when(queries.insertClass(
            "Operating Systems",
            "CSE312",
            null,
            "Dr. Ali",
            null,
            "Fall",
            "2026/2027",
            3,
            2023,
            "active"))
        .thenReturn(courseId);
    when(queries.findClass(courseId)).thenReturn(Optional.of(course(courseId, "Operating Systems")));
    when(queries.findUser(targetId))
        .thenReturn(Optional.of(user(targetId, "karim", List.of("STUDENT"))));

    AdminClassItem created =
        service.createClass(
            actorId,
            new CreateClassRequest(
                " Operating Systems ",
                "cse312",
                null,
                "Dr. Ali",
                null,
                "Fall",
                "2026/2027",
                3,
                2023,
                "active"));
    assertEquals(courseId, created.id());

    service.assignClassRole(
        actorId, courseId, new AssignClassRoleRequest(targetId, "leader", "Elected"));
    verify(queries).assignClassRole(courseId, targetId, "LEADER");
    verify(queries)
        .recordAudit(
            eq(actorId), eq("ASSIGN_CLASS_ROLE"), eq("course"), eq(courseId), any(), eq("Elected"));
  }

  @Test
  void filtersClassesByTrimmedSemester() {
    when(queries.listClasses("algo", "active", "Fall")).thenReturn(List.of());

    assertEquals(List.of(), service.listClasses("algo", "active", " Fall "));
    verify(queries).listClasses("algo", "active", "Fall");
  }

  @Test
  void rejectsRemovedCoLeaderClassRole() {
    ResponseStatusException err =
        assertThrows(
            ResponseStatusException.class,
            () ->
                service.assignClassRole(
                    actorId,
                    UUID.randomUUID(),
                    new AssignClassRoleRequest(targetId, "CO_LEADER", null)));
    assertEquals(HttpStatus.BAD_REQUEST, err.getStatusCode());
  }

  @Test
  void reviewsEnrollmentAndEvictsResourceCache() {
    UUID requestId = UUID.randomUUID();
    UUID courseId = UUID.randomUUID();
    AdminEnrollmentRequestItem pending =
        new AdminEnrollmentRequestItem(
            requestId,
            courseId,
            "Algorithms",
            "CSE301",
            targetId,
            "nour",
            "nour@example.test",
            "pending",
            "Please add me",
            null,
            OffsetDateTime.now(),
            null);
    AdminEnrollmentRequestItem approved =
        new AdminEnrollmentRequestItem(
            requestId,
            courseId,
            "Algorithms",
            "CSE301",
            targetId,
            "nour",
            "nour@example.test",
            "approved",
            "Please add me",
            null,
            pending.createdAt(),
            OffsetDateTime.now());
    when(queries.findEnrollmentRequest(requestId))
        .thenReturn(Optional.of(pending))
        .thenReturn(Optional.of(approved));

    AdminEnrollmentRequestItem result =
        service.reviewEnrollmentRequest(
            actorId, requestId, new ReviewEnrollmentRequest("approved", null));
    assertEquals("approved", result.status());
    verify(queries).reviewEnrollmentRequest(requestId, courseId, targetId, actorId, "approved", null);

    UUID resourceId = UUID.randomUUID();
    AdminResourceItem resource =
        new AdminResourceItem(
            resourceId,
            courseId,
            "Algorithms",
            "CSE301",
            "sheet",
            "Sheet 1",
            "https://drive.google.com/file/d/abc/view",
            true,
            true,
            1024L,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(queries.findResource(resourceId)).thenReturn(Optional.of(resource));
    when(fileService.evictCache(resourceId)).thenReturn(true);

    service.setResourceRelease(actorId, resourceId, new SetResourceReleaseRequest(false, "Typo"));
    verify(queries).setResourceReleased(resourceId, false);

    service.evictResourceCache(actorId, resourceId, "Stale PDF");
    verify(fileService).evictCache(resourceId);
  }

  @Test
  void resolvesChatReportAndOptionallyDeletesMessage() {
    UUID reportId = UUID.randomUUID();
    UUID messageId = UUID.randomUUID();
    UUID roomId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    ReportTarget target =
        new ReportTarget(reportId, messageId, roomId, classId, targetId, "OPEN");
    when(queries.findReport(reportId)).thenReturn(Optional.of(target));

    service.resolveReport(
        actorId, reportId, new ResolveReportRequest("ACTIONED", true, "Exam leak"));

    verify(queries).resolveReport(target, actorId, "ACTIONED", true, "Exam leak");
    verify(queries)
        .recordAudit(
            eq(actorId),
            eq("RESOLVE_CHAT_REPORT"),
            eq("chat_report"),
            eq(reportId),
            any(),
            eq("Exam leak"));
  }

  private static AdminUserItem user(UUID id, String username, List<String> roles) {
    return new AdminUserItem(
        id,
        username,
        username + "@example.test",
        roles,
        true,
        false,
        "NONE",
        1,
        OffsetDateTime.now());
  }

  private static AdminClassItem course(UUID id, String name) {
    return new AdminClassItem(
        id,
        name,
        "CSE312",
        null,
        "Dr. Ali",
        null,
        "Fall",
        "2026/2027",
        3,
        2023,
        "active",
        0,
        0,
        0,
        0,
        0,
        List.of(),
        OffsetDateTime.now());
  }
}
