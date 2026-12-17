package com.example.rafiq.classes.controller;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.classes.api.ClassWorkspaceDtos.*;
import com.example.rafiq.classes.service.ClassWorkspaceService;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/classes")
public class ClassesController {
  private final ClassWorkspaceService service;

  public ClassesController(ClassWorkspaceService service) {
    this.service = service;
  }

  @GetMapping
  public ResponseEntity<Items<ClassCard>> listClasses(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    return privateResponse(service.listClasses(studentId(account)));
  }

  @GetMapping("/{courseId}")
  public ResponseEntity<ClassDetail> getClassDetail(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID courseId) {
    return privateResponse(service.getClassDetail(studentId(account), courseId));
  }

  @PatchMapping("/{courseId}/pin")
  public ResponseEntity<PinClassResponse> pinClass(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @RequestBody PinClassRequest request) {
    return privateResponse(
        service.setPinned(studentId(account), courseId, request == null ? null : request.pinned()));
  }

  private static UUID studentId(AuthenticatedAccount account) {
    if (account == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }
    return account.getUserId();
  }

  private static <T> ResponseEntity<T> privateResponse(T body) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate()).body(body);
  }
}
