package com.example.rafiq.dashboard.controller;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.dashboard.api.DashboardDtos.CalendarEvent;
import com.example.rafiq.dashboard.api.DashboardDtos.CourseOptionDto;
import com.example.rafiq.dashboard.api.DashboardDtos.Items;
import com.example.rafiq.dashboard.api.DashboardDtos.CreateStudySessionRequest;
import com.example.rafiq.dashboard.api.DashboardDtos.CreateTaskRequest;
import com.example.rafiq.dashboard.api.DashboardDtos.DashboardOverview;
import com.example.rafiq.dashboard.api.DashboardDtos.StudyGoal;
import com.example.rafiq.dashboard.api.DashboardDtos.StudySession;
import com.example.rafiq.dashboard.api.DashboardDtos.Task;
import com.example.rafiq.dashboard.api.DashboardDtos.UpdateStudySessionRequest;
import com.example.rafiq.dashboard.api.DashboardDtos.UpdateTaskRequest;
import com.example.rafiq.dashboard.service.DashboardService;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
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
@RequestMapping("/api/v1/dashboard")
public class DashboardController {
  private final DashboardService service;

  public DashboardController(DashboardService service) {
    this.service = service;
  }

  @GetMapping("/overview")
  public ResponseEntity<DashboardOverview> overview(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    return privateResponse(service.overview(requireAccount(account)));
  }

  @GetMapping("/courses")
  public ResponseEntity<Items<CourseOptionDto>> courses(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    return privateResponse(service.courseOptions(requireAccount(account)));
  }

  @GetMapping("/calendar")
  public ResponseEntity<Items<CalendarEvent>> calendar(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      @RequestParam(required = false) String types,
      @RequestParam(required = false) UUID courseId) {
    UUID student = requireAccount(account).getUserId();
    return privateResponse(
        service.calendar(
            student, parseDateTime(from, "from"), parseDateTime(to, "to"), types, courseId));
  }

  @GetMapping("/tasks")
  public ResponseEntity<Items<Task>> tasks(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) UUID courseId) {
    return privateResponse(service.tasks(requireAccount(account).getUserId(), status, courseId));
  }

  @PostMapping("/tasks")
  public ResponseEntity<Task> createTask(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestBody CreateTaskRequest request) {
    return created(service.createTask(requireAccount(account).getUserId(), request));
  }

  @PatchMapping("/tasks/{taskId}")
  public ResponseEntity<Task> updateTask(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID taskId,
      @RequestBody UpdateTaskRequest request) {
    return privateResponse(
        service.updateTask(requireAccount(account).getUserId(), taskId, request));
  }

  @DeleteMapping("/tasks/{taskId}")
  public ResponseEntity<Void> deleteTask(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID taskId) {
    service.deleteTask(requireAccount(account).getUserId(), taskId);
    return noContent();
  }

  @GetMapping("/study-sessions")
  public ResponseEntity<Items<StudySession>> studySessions(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      @RequestParam(required = false) UUID courseId) {
    return privateResponse(
        service.studySessions(
            requireAccount(account).getUserId(),
            parseDateTime(from, "from"),
            parseDateTime(to, "to"),
            courseId));
  }

  @PostMapping("/study-sessions")
  public ResponseEntity<StudySession> createStudySession(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestBody CreateStudySessionRequest request) {
    return created(service.createStudySession(requireAccount(account).getUserId(), request));
  }

  @PatchMapping("/study-sessions/{sessionId}")
  public ResponseEntity<StudySession> updateStudySession(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID sessionId,
      @RequestBody UpdateStudySessionRequest request) {
    return privateResponse(
        service.updateStudySession(requireAccount(account).getUserId(), sessionId, request));
  }

  @DeleteMapping("/study-sessions/{sessionId}")
  public ResponseEntity<Void> deleteStudySession(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID sessionId) {
    service.deleteStudySession(requireAccount(account).getUserId(), sessionId);
    return noContent();
  }

  @GetMapping("/study-goal")
  public ResponseEntity<StudyGoal> studyGoal(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    return privateResponse(service.studyGoal(requireAccount(account).getUserId()));
  }

  @PutMapping("/study-goal")
  public ResponseEntity<StudyGoal> updateStudyGoal(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestBody StudyGoal request) {
    return privateResponse(service.updateStudyGoal(requireAccount(account).getUserId(), request));
  }

  private static AuthenticatedAccount requireAccount(AuthenticatedAccount account) {
    if (account == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }
    return account;
  }

  private static OffsetDateTime parseDateTime(String raw, String field) {
    if (raw == null || raw.isBlank()) return null;
    try {
      return OffsetDateTime.parse(raw.strip());
    } catch (DateTimeParseException ex) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Invalid " + field + " timestamp");
    }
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
    return ResponseEntity.noContent()
        .cacheControl(CacheControl.noStore().cachePrivate())
        .build();
  }
}
