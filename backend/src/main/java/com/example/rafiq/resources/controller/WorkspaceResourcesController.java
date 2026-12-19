package com.example.rafiq.resources.controller;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.resources.api.WorkspaceResourceDtos.*;
import com.example.rafiq.resources.service.WorkspaceResourceService;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping({"/api/v1/resources", "/api/resources"})
public class WorkspaceResourcesController {
  private static final Set<String> KINDS =
      Set.of("sheet", "lab", "lecture", "reference", "exam", "past-paper");
  private static final Set<String> ASSIGNMENTS = Set.of("sheet", "lab");
  private static final Set<String> SUBMISSION_STATUSES = Set.of("submitted", "unsubmitted");
  private static final Set<String> SCOPES = Set.of("class", "mine");
  private final WorkspaceResourceService service;

  public WorkspaceResourcesController(WorkspaceResourceService service) {
    this.service = service;
  }

  @GetMapping("/overview")
  public ResponseEntity<Overview> overview(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) UUID courseId,
      @RequestParam(required = false) String scope) {
    studentId(account);
    String resolvedScope = optionalOption(scope, SCOPES);
    return privateResponse(
        service.overview(account, courseId, resolvedScope == null ? "class" : resolvedScope));
  }

  @PutMapping("/{resourceId}/progress")
  public ResponseEntity<Resume> updateProgress(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID resourceId,
      @RequestBody UpdateProgressRequest request) {
    Resume updated = service.updateProgress(studentId(account), resourceId, request);
    if (updated == null) {
      return ResponseEntity.noContent()
          .cacheControl(CacheControl.noStore().cachePrivate())
          .build();
    }
    return privateResponse(updated);
  }

  @PostMapping("/classmate-help")
  public ResponseEntity<ClassmateHelpItem> submitClassmateHelp(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestBody SubmitClassmateHelpRequest request) {
    studentId(account);
    return ResponseEntity.status(HttpStatus.CREATED)
        .cacheControl(CacheControl.noStore().cachePrivate())
        .body(service.submitClassmateHelp(account, request));
  }

  @PatchMapping("/classmate-help/{helpId}/moderation")
  public ResponseEntity<ClassmateHelpItem> moderateClassmateHelp(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID helpId,
      @RequestBody ModerateClassmateHelpRequest request) {
    studentId(account);
    return privateResponse(service.moderateClassmateHelp(account, helpId, request));
  }

  @PostMapping("/classmate-help/{helpId}/helped")
  public ResponseEntity<HelpVoteResponse> voteClassmateHelp(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID helpId) {
    return privateResponse(service.voteClassmateHelp(studentId(account), helpId));
  }

  @DeleteMapping("/classmate-help/{helpId}/helped")
  public ResponseEntity<HelpVoteResponse> unvoteClassmateHelp(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID helpId) {
    return privateResponse(service.unvoteClassmateHelp(studentId(account), helpId));
  }

  @GetMapping("/enrolled-courses")
  public ResponseEntity<Items<Course>> courses(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    return privateResponse(service.courses(studentId(account)));
  }

  @GetMapping("/search")
  public ResponseEntity<Search> search(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String kind,
      @RequestParam(required = false) UUID courseId) {
    UUID student = studentId(account);
    String query = normalizeQuery(q);
    String type = optionalOption(kind, KINDS);
    if (query.isEmpty() && type == null && courseId == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Enter a query or choose a filter");
    }
    return privateResponse(service.search(student, query, type, courseId));
  }

  @GetMapping("/sheets-labs")
  public ResponseEntity<Items<Assignment>> assignments(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String kind,
      @RequestParam(required = false) UUID courseId,
      @RequestParam(required = false) String submissionStatus) {
    return privateResponse(
        service.assignments(
            studentId(account),
            normalizeQuery(q),
            optionalOption(kind, ASSIGNMENTS),
            courseId,
            optionalOption(submissionStatus, SUBMISSION_STATUSES)));
  }

  @GetMapping("/lectures")
  public ResponseEntity<Items<Summary>> lectures(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) UUID courseId) {
    return privateResponse(service.lectures(studentId(account), normalizeQuery(q), courseId));
  }

  @GetMapping("/saved")
  public ResponseEntity<SavedLibrary> saved(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    return privateResponse(service.saved(studentId(account)));
  }

  @PostMapping("/saved/folders")
  public ResponseEntity<Folder> createFolder(
      @AuthenticationPrincipal AuthenticatedAccount account, @RequestBody CreateFolder request) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .cacheControl(CacheControl.noStore().cachePrivate())
        .body(service.createFolder(studentId(account), request.name()));
  }

  @PatchMapping("/saved/{bookmarkId}")
  public ResponseEntity<Bookmark> move(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID bookmarkId,
      @RequestBody MoveBookmark request) {
    return privateResponse(
        service.moveBookmark(studentId(account), bookmarkId, request.folderId()));
  }

  private static UUID studentId(AuthenticatedAccount account) {
    if (account == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    return account.getUserId();
  }

  private static String normalizeQuery(String raw) {
    String query = raw == null ? "" : raw.strip();
    if (query.length() > 200)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Query is too long");
    return query;
  }

  private static String optionalOption(String value, Set<String> allowed) {
    if (value == null || value.isBlank()) return null;
    if (!allowed.contains(value))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid filter value");
    return value;
  }

  private static <T> ResponseEntity<T> privateResponse(T response) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore().cachePrivate())
        .body(response);
  }
}
