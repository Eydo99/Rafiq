package com.example.rafiq.dashboard.controller;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.dashboard.api.DashboardDtos.AssignmentItem;
import com.example.rafiq.dashboard.api.DashboardDtos.CourseEventItem;
import com.example.rafiq.dashboard.api.DashboardDtos.Items;
import com.example.rafiq.dashboard.api.DashboardDtos.LectureSchedule;
import com.example.rafiq.dashboard.api.DashboardDtos.SaveAssignmentRequest;
import com.example.rafiq.dashboard.api.DashboardDtos.SaveCourseEventRequest;
import com.example.rafiq.dashboard.api.DashboardDtos.SaveLectureScheduleRequest;
import com.example.rafiq.dashboard.service.ClassPlanningService;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/classes/{courseId}")
public class ClassPlanningController {
  private final ClassPlanningService service;

  public ClassPlanningController(ClassPlanningService service) {
    this.service = service;
  }

  @GetMapping("/lecture-schedules")
  public ResponseEntity<Items<LectureSchedule>> lectureSchedules(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID courseId) {
    return privateResponse(service.lectureSchedules(requireAccount(account), courseId));
  }

  @PostMapping("/lecture-schedules")
  public ResponseEntity<LectureSchedule> createLectureSchedule(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @RequestBody SaveLectureScheduleRequest request) {
    return created(
        service.createLectureSchedule(requireAccount(account), courseId, request));
  }

  @PatchMapping("/lecture-schedules/{scheduleId}")
  public ResponseEntity<LectureSchedule> updateLectureSchedule(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @PathVariable UUID scheduleId,
      @RequestBody SaveLectureScheduleRequest request) {
    return privateResponse(
        service.updateLectureSchedule(requireAccount(account), courseId, scheduleId, request));
  }

  @DeleteMapping("/lecture-schedules/{scheduleId}")
  public ResponseEntity<Void> deleteLectureSchedule(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @PathVariable UUID scheduleId) {
    service.deleteLectureSchedule(requireAccount(account), courseId, scheduleId);
    return noContent();
  }

  @GetMapping("/events")
  public ResponseEntity<Items<CourseEventItem>> courseEvents(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID courseId) {
    return privateResponse(service.courseEvents(requireAccount(account), courseId));
  }

  @PostMapping("/events")
  public ResponseEntity<CourseEventItem> createCourseEvent(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @RequestBody SaveCourseEventRequest request) {
    return created(service.createCourseEvent(requireAccount(account), courseId, request));
  }

  @PatchMapping("/events/{eventId}")
  public ResponseEntity<CourseEventItem> updateCourseEvent(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @PathVariable UUID eventId,
      @RequestBody SaveCourseEventRequest request) {
    return privateResponse(
        service.updateCourseEvent(requireAccount(account), courseId, eventId, request));
  }

  @DeleteMapping("/events/{eventId}")
  public ResponseEntity<Void> deleteCourseEvent(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @PathVariable UUID eventId) {
    service.deleteCourseEvent(requireAccount(account), courseId, eventId);
    return noContent();
  }

  @GetMapping("/assignments")
  public ResponseEntity<Items<AssignmentItem>> assignments(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID courseId) {
    return privateResponse(service.assignments(requireAccount(account), courseId));
  }

  @PostMapping("/assignments")
  public ResponseEntity<AssignmentItem> createAssignment(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @RequestBody SaveAssignmentRequest request) {
    return created(service.createAssignment(requireAccount(account), courseId, request));
  }

  @PatchMapping("/assignments/{resourceId}")
  public ResponseEntity<AssignmentItem> updateAssignment(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @PathVariable UUID resourceId,
      @RequestBody SaveAssignmentRequest request) {
    return privateResponse(
        service.updateAssignment(requireAccount(account), courseId, resourceId, request));
  }

  @DeleteMapping("/assignments/{resourceId}")
  public ResponseEntity<Void> deleteAssignment(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID courseId,
      @PathVariable UUID resourceId) {
    service.deleteAssignment(requireAccount(account), courseId, resourceId);
    return noContent();
  }

  private static AuthenticatedAccount requireAccount(AuthenticatedAccount account) {
    if (account == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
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
    return ResponseEntity.noContent()
        .cacheControl(CacheControl.noStore().cachePrivate())
        .build();
  }
}
