package com.example.rafiq.admin.controller;

import com.example.rafiq.admin.api.AdminDtos.*;
import com.example.rafiq.admin.service.AdminService;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {
  private final AdminService service;

  public AdminController(AdminService service) {
    this.service = service;
  }

  @GetMapping("/overview")
  public ResponseEntity<AdminOverview> overview(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    requireAdmin(account);
    return privateResponse(service.overview());
  }

  @GetMapping("/users")
  public ResponseEntity<Items<AdminUserItem>> listUsers(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String role,
      @RequestParam(required = false) Integer limit) {
    requireAdmin(account);
    return privateResponse(new Items<>(service.listUsers(q, role, limit)));
  }

  @PutMapping("/users/{userId}/roles")
  public ResponseEntity<AdminUserItem> updateUserRoles(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID userId,
      @RequestBody UpdateUserRolesRequest request) {
    UUID actorId = requireAdmin(account).getUserId();
    return privateResponse(service.updateUserRoles(actorId, userId, request));
  }

  @DeleteMapping("/users/{userId}/mfa")
  public ResponseEntity<AdminUserItem> resetUserMfa(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID userId,
      @RequestParam(required = false) String reason) {
    UUID actorId = requireAdmin(account).getUserId();
    return privateResponse(service.resetUserMfa(actorId, userId, reason));
  }

  @GetMapping("/classes")
  public ResponseEntity<Items<AdminClassItem>> listClasses(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String semester) {
    requireAdmin(account);
    return privateResponse(new Items<>(service.listClasses(q, status, semester)));
  }

  @PostMapping("/classes")
  public ResponseEntity<AdminClassItem> createClass(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestBody CreateClassRequest request) {
    UUID actorId = requireAdmin(account).getUserId();
    return created(service.createClass(actorId, request));
  }

  @PatchMapping("/classes/{courseId}")
  public ResponseEntity<AdminClassItem> updateClass(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @RequestBody UpdateClassRequest request) {
    UUID actorId = requireAdmin(account).getUserId();
    return privateResponse(service.updateClass(actorId, courseId, request));
  }

  @PutMapping("/classes/{courseId}/leader")
  public ResponseEntity<AdminClassItem> assignClassRole(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @RequestBody AssignClassRoleRequest request) {
    UUID actorId = requireAdmin(account).getUserId();
    return privateResponse(service.assignClassRole(actorId, courseId, request));
  }

  @GetMapping("/enrollment-requests")
  public ResponseEntity<Items<AdminEnrollmentRequestItem>> listEnrollmentRequests(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String status) {
    requireAdmin(account);
    return privateResponse(new Items<>(service.listEnrollmentRequests(status)));
  }

  @PatchMapping("/enrollment-requests/{requestId}")
  public ResponseEntity<AdminEnrollmentRequestItem> reviewEnrollmentRequest(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID requestId,
      @RequestBody ReviewEnrollmentRequest request) {
    UUID actorId = requireAdmin(account).getUserId();
    return privateResponse(service.reviewEnrollmentRequest(actorId, requestId, request));
  }

  @GetMapping("/resources")
  public ResponseEntity<Items<AdminResourceItem>> listResources(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) UUID courseId,
      @RequestParam(defaultValue = "false") boolean cachedOnly) {
    requireAdmin(account);
    return privateResponse(new Items<>(service.listResources(q, courseId, cachedOnly)));
  }

  @PatchMapping("/resources/{resourceId}/release")
  public ResponseEntity<AdminResourceItem> setResourceRelease(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID resourceId,
      @RequestBody SetResourceReleaseRequest request) {
    UUID actorId = requireAdmin(account).getUserId();
    return privateResponse(service.setResourceRelease(actorId, resourceId, request));
  }

  @DeleteMapping("/resources/{resourceId}/cache")
  public ResponseEntity<Void> evictResourceCache(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID resourceId,
      @RequestParam(required = false) String reason) {
    UUID actorId = requireAdmin(account).getUserId();
    service.evictResourceCache(actorId, resourceId, reason);
    return noContent();
  }

  @GetMapping("/moderation")
  public ResponseEntity<ModerationSnapshot> moderation(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    requireAdmin(account);
    return privateResponse(service.moderation());
  }

  @PatchMapping("/moderation/reports/{reportId}")
  public ResponseEntity<Void> resolveReport(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID reportId,
      @RequestBody ResolveReportRequest request) {
    UUID actorId = requireAdmin(account).getUserId();
    service.resolveReport(actorId, reportId, request);
    return noContent();
  }

  @PatchMapping("/moderation/rooms/{roomId}/lock")
  public ResponseEntity<Void> setRoomLocked(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID roomId,
      @RequestBody SetRoomLockRequest request) {
    UUID actorId = requireAdmin(account).getUserId();
    service.setRoomLocked(actorId, roomId, request);
    return noContent();
  }

  @DeleteMapping("/moderation/mutes/{muteId}")
  public ResponseEntity<Void> liftMute(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID muteId) {
    UUID actorId = requireAdmin(account).getUserId();
    service.liftMute(actorId, muteId);
    return noContent();
  }

  @GetMapping("/audit-logs")
  public ResponseEntity<Items<AuditLogEntry>> listAuditLogs(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String action,
      @RequestParam(required = false) Integer limit) {
    requireAdmin(account);
    return privateResponse(new Items<>(service.listAuditLogs(action, limit)));
  }

  private static AuthenticatedAccount requireAdmin(AuthenticatedAccount account) {
    if (account == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }
    if (!account.getRoleCodes().contains("ADMIN")) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin role required");
    }
    return account;
  }

  private static <T> ResponseEntity<T> privateResponse(T body) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate()).body(body);
  }

  private static <T> ResponseEntity<T> created(T body) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .cacheControl(CacheControl.noStore().cachePrivate())
        .body(body);
  }

  private static ResponseEntity<Void> noContent() {
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore().cachePrivate()).build();
  }
}
