package com.example.rafiq.planner.controller;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.planner.api.PlannerDtos.AcademicClassDto;
import com.example.rafiq.planner.api.PlannerDtos.AcademicTermDto;
import com.example.rafiq.planner.api.PlannerDtos.AssignClassLeaderRequest;
import com.example.rafiq.planner.api.PlannerDtos.AttachCourseRequest;
import com.example.rafiq.planner.api.PlannerDtos.ClassConflictDto;
import com.example.rafiq.planner.api.PlannerDtos.ClassLeaderDto;
import com.example.rafiq.planner.api.PlannerDtos.CopyScheduleRequest;
import com.example.rafiq.planner.api.PlannerDtos.Items;
import com.example.rafiq.planner.api.PlannerDtos.PlannerEventDto;
import com.example.rafiq.planner.api.PlannerDtos.PublishScheduleRequest;
import com.example.rafiq.planner.api.PlannerDtos.PublishScheduleResult;
import com.example.rafiq.planner.api.PlannerDtos.SaveAcademicClassRequest;
import com.example.rafiq.planner.api.PlannerDtos.SaveAcademicTermRequest;
import com.example.rafiq.planner.api.PlannerDtos.SaveSessionExceptionRequest;
import com.example.rafiq.planner.api.PlannerDtos.SaveSessionSeriesRequest;
import com.example.rafiq.planner.api.PlannerDtos.SaveTermBlackoutRequest;
import com.example.rafiq.planner.api.PlannerDtos.ScheduleImportRequest;
import com.example.rafiq.planner.api.PlannerDtos.ScheduleImportResult;
import com.example.rafiq.planner.api.PlannerDtos.SessionExceptionDto;
import com.example.rafiq.planner.api.PlannerDtos.SessionSeriesDto;
import com.example.rafiq.planner.api.PlannerDtos.TermBlackoutDto;
import com.example.rafiq.planner.service.ClassAutomationService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1")
public class ClassAutomationController {
  private final ClassAutomationService service;

  public ClassAutomationController(ClassAutomationService service) {
    this.service = service;
  }

  // --- Academic Classes & Terms ---

  @GetMapping("/academic-classes")
  public ResponseEntity<Items<AcademicClassDto>> listClasses(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    return privateResponse(service.listClasses(requireAccount(account)));
  }

  @PostMapping("/academic-classes")
  public ResponseEntity<AcademicClassDto> createClass(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestBody SaveAcademicClassRequest request) {
    return created(service.createClass(requireAccount(account), request));
  }

  @PostMapping("/academic-classes/{classId}/leaders")
  public ResponseEntity<Items<ClassLeaderDto>> assignLeader(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID classId,
      @RequestBody AssignClassLeaderRequest request) {
    return privateResponse(service.assignLeader(requireAccount(account), classId, request));
  }

  @PostMapping("/academic-classes/{classId}/courses")
  public ResponseEntity<AcademicClassDto> attachCourse(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID classId,
      @RequestBody AttachCourseRequest request) {
    return privateResponse(service.attachCourse(requireAccount(account), classId, request));
  }

  @GetMapping("/academic-classes/{classId}/terms")
  public ResponseEntity<Items<AcademicTermDto>> listTerms(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID classId) {
    return privateResponse(service.listTerms(requireAccount(account), classId));
  }

  @PostMapping("/academic-classes/{classId}/terms")
  public ResponseEntity<AcademicTermDto> createTerm(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID classId,
      @RequestBody SaveAcademicTermRequest request) {
    return created(service.createTerm(requireAccount(account), classId, request));
  }

  @PatchMapping("/academic-classes/{classId}/terms/{termId}")
  public ResponseEntity<AcademicTermDto> updateTerm(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID classId,
      @PathVariable UUID termId,
      @RequestBody SaveAcademicTermRequest request) {
    return privateResponse(service.updateTerm(requireAccount(account), classId, termId, request));
  }

  @PostMapping("/academic-classes/{classId}/terms/{termId}/blackouts")
  public ResponseEntity<TermBlackoutDto> createBlackout(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID classId,
      @PathVariable UUID termId,
      @RequestBody SaveTermBlackoutRequest request) {
    return created(service.createBlackout(requireAccount(account), classId, termId, request));
  }

  @DeleteMapping("/academic-classes/{classId}/terms/{termId}/blackouts/{blackoutId}")
  public ResponseEntity<Void> deleteBlackout(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID classId,
      @PathVariable UUID termId,
      @PathVariable UUID blackoutId) {
    service.deleteBlackout(requireAccount(account), classId, termId, blackoutId);
    return noContent();
  }

  @PostMapping("/academic-classes/{classId}/schedule/import")
  public ResponseEntity<ScheduleImportResult> importClassSchedule(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID classId,
      @RequestBody ScheduleImportRequest request) {
    return created(service.importSchedule(requireAccount(account), classId, request));
  }

  @PostMapping("/academic-classes/{classId}/schedule/publish")
  public ResponseEntity<PublishScheduleResult> publishClassSchedule(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID classId,
      @RequestBody(required = false) PublishScheduleRequest request) {
    return privateResponse(service.publishClassSchedule(requireAccount(account), classId, request));
  }

  @GetMapping("/academic-classes/{classId}/schedule/preview")
  public ResponseEntity<Items<PlannerEventDto>> previewClassSchedule(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID classId,
      @RequestParam(required = false) UUID courseId,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to) {
    return privateResponse(
        service.previewClassSchedule(
            requireAccount(account),
            classId,
            courseId,
            parseDateTime(from, "from"),
            parseDateTime(to, "to")));
  }

  @GetMapping("/academic-classes/{classId}/schedule/conflicts")
  public ResponseEntity<Items<ClassConflictDto>> classConflicts(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID classId) {
    return privateResponse(service.classConflicts(requireAccount(account), classId));
  }

  // --- Course Session Series, Exceptions, Bulk Import, Publish, Copy & Conflicts ---

  @GetMapping({"/courses/{courseId}/sessions", "/classes/{courseId}/sessions"})
  public ResponseEntity<Items<SessionSeriesDto>> listCourseSessions(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID courseId) {
    return privateResponse(service.listCourseSessions(requireAccount(account), courseId));
  }

  @PostMapping({"/courses/{courseId}/sessions", "/classes/{courseId}/sessions"})
  public ResponseEntity<SessionSeriesDto> createCourseSession(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @RequestBody SaveSessionSeriesRequest request) {
    return created(service.createSessionSeries(requireAccount(account), courseId, request));
  }

  @PatchMapping({
    "/courses/{courseId}/sessions/{seriesId}",
    "/classes/{courseId}/sessions/{seriesId}"
  })
  public ResponseEntity<SessionSeriesDto> updateCourseSession(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @PathVariable UUID seriesId,
      @RequestBody SaveSessionSeriesRequest request) {
    return privateResponse(
        service.updateSessionSeries(requireAccount(account), courseId, seriesId, request));
  }

  @DeleteMapping({
    "/courses/{courseId}/sessions/{seriesId}",
    "/classes/{courseId}/sessions/{seriesId}"
  })
  public ResponseEntity<Void> deleteCourseSession(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @PathVariable UUID seriesId) {
    service.deleteSessionSeries(requireAccount(account), courseId, seriesId);
    return noContent();
  }

  @PostMapping({
    "/courses/{courseId}/sessions/{seriesId}/exceptions",
    "/classes/{courseId}/sessions/{seriesId}/exceptions"
  })
  public ResponseEntity<SessionExceptionDto> upsertSessionException(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @PathVariable UUID seriesId,
      @RequestBody SaveSessionExceptionRequest request) {
    return created(
        service.upsertSessionException(requireAccount(account), courseId, seriesId, request));
  }

  @DeleteMapping({
    "/courses/{courseId}/sessions/{seriesId}/exceptions/{exceptionId}",
    "/classes/{courseId}/sessions/{seriesId}/exceptions/{exceptionId}"
  })
  public ResponseEntity<Void> deleteSessionException(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @PathVariable UUID seriesId,
      @PathVariable UUID exceptionId) {
    service.deleteSessionException(requireAccount(account), courseId, seriesId, exceptionId);
    return noContent();
  }

  @PostMapping("/courses/{courseId}/sessions/import")
  public ResponseEntity<ScheduleImportResult> importCourseSchedule(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @RequestBody ScheduleImportRequest request) {
    ScheduleImportRequest resolved =
        new ScheduleImportRequest(
            courseId,
            request != null ? request.text() : null,
            request != null ? request.timezone() : null,
            request != null ? request.validFrom() : null,
            request != null ? request.validUntil() : null);
    return created(service.importSchedule(requireAccount(account), null, resolved));
  }

  @PostMapping("/courses/{courseId}/sessions/publish")
  public ResponseEntity<PublishScheduleResult> publishCourseSchedule(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID courseId) {
    return privateResponse(service.publishCourseSchedule(requireAccount(account), courseId));
  }

  @PostMapping("/courses/{courseId}/sessions/copy")
  public ResponseEntity<Items<SessionSeriesDto>> copyCourseSchedule(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @RequestBody CopyScheduleRequest request) {
    CopyScheduleRequest resolved =
        new CopyScheduleRequest(
            request != null ? request.sourceCourseId() : null,
            courseId,
            request != null ? request.validFrom() : null);
    return created(service.copyCourseSchedule(requireAccount(account), resolved));
  }

  @GetMapping("/courses/{courseId}/sessions/conflicts")
  public ResponseEntity<Items<ClassConflictDto>> courseConflicts(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID courseId) {
    return privateResponse(service.courseConflicts(requireAccount(account), courseId));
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
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + field + " timestamp");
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
