package com.example.rafiq.project.controller;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.project.dto.InviteProjectMemberRequest;
import com.example.rafiq.project.dto.PendingProjectInvitation;
import com.example.rafiq.project.dto.ProjectMemberInvitation;
import com.example.rafiq.project.exception.InvitationException;
import com.example.rafiq.project.service.ProjectMemberService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/projects")
public class ProjectMemberController {

  private final ProjectMemberService service;

  public ProjectMemberController(ProjectMemberService service) {
    this.service = service;
  }

  @PostMapping("/{projectId}/members")
  public ResponseEntity<ProjectMemberInvitation> invite(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID projectId,
      @Valid @RequestBody InviteProjectMemberRequest request) {

    return ResponseEntity.status(HttpStatus.CREATED)
        .cacheControl(CacheControl.noStore().cachePrivate())
        .body(service.invite(projectId, userId(account), request));
  }

  @GetMapping("/invitations")
  public ResponseEntity<List<PendingProjectInvitation>> listInvitations(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore().cachePrivate())
        .body(service.listPendingInvitations(userId(account)));
  }

  @DeleteMapping("/{projectId}/members/{userId}")
  public ResponseEntity<Void> removeMember(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID projectId,
      @PathVariable("userId") UUID targetUserId) {
    service.removeMember(projectId, userId(account), targetUserId);
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore().cachePrivate()).build();
  }

  @PostMapping("/{projectId}/invitations/accept")
  public ResponseEntity<Void> acceptInvitation(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID projectId) {
    service.acceptInvitation(projectId, userId(account));
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore().cachePrivate()).build();
  }

  @DeleteMapping("/{projectId}/invitations/decline")
  public ResponseEntity<Void> declineInvitation(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID projectId) {
    service.declineInvitation(projectId, userId(account));
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore().cachePrivate()).build();
  }

  private static UUID userId(AuthenticatedAccount account) {
    if (account == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }
    return account.getUserId();
  }

  @ExceptionHandler(InvitationException.class)
  public ResponseEntity<InvitationError> handleInvitationError(InvitationException exception) {
    return ResponseEntity.status(exception.getStatusCode())
        .cacheControl(CacheControl.noStore().cachePrivate())
        .body(new InvitationError(exception.getCode(), exception.getReason()));
  }

  public record InvitationError(String code, String message) {}
}
