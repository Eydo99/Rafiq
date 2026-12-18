package com.example.rafiq.dashboard.service;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.classes.persistence.ClassWorkspaceQueries;
import com.example.rafiq.dashboard.api.DashboardDtos.AssignmentItem;
import com.example.rafiq.dashboard.api.DashboardDtos.CourseEventItem;
import com.example.rafiq.dashboard.api.DashboardDtos.Items;
import com.example.rafiq.dashboard.api.DashboardDtos.LectureSchedule;
import com.example.rafiq.dashboard.api.DashboardDtos.SaveAssignmentRequest;
import com.example.rafiq.dashboard.api.DashboardDtos.SaveCourseEventRequest;
import com.example.rafiq.dashboard.api.DashboardDtos.SaveLectureScheduleRequest;
import com.example.rafiq.dashboard.persistence.ClassPlanningStore;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ClassPlanningService {
  private static final Set<String> EVENT_KINDS = Set.of("exam", "other", "makeup");
  private static final Set<String> ASSIGNMENT_KINDS = Set.of("sheet", "lab");
  private static final String DEFAULT_TIMEZONE = "Africa/Cairo";
  private static final ZoneOffset APP_OFFSET = ZoneOffset.UTC;

  private final ClassPlanningStore store;
  private final ClassWorkspaceQueries classQueries;

  public ClassPlanningService(ClassPlanningStore store, ClassWorkspaceQueries classQueries) {
    this.store = store;
    this.classQueries = classQueries;
  }

  @Transactional(readOnly = true)
  public Items<LectureSchedule> lectureSchedules(AuthenticatedAccount actor, UUID courseId) {
    requireReader(actor, courseId);
    return new Items<>(store.lectureSchedules(courseId));
  }

  @Transactional
  public LectureSchedule createLectureSchedule(
      AuthenticatedAccount actor, UUID courseId, SaveLectureScheduleRequest request) {
    requireManager(actor, courseId);
    ScheduleValues values = normalizeSchedule(request, null);
    return store.createLectureSchedule(
        courseId,
        actor.getUserId(),
        values.title(),
        values.location(),
        values.dayOfWeek(),
        values.startTime(),
        values.endTime(),
        values.timezone(),
        values.validFrom(),
        values.validUntil());
  }

  @Transactional
  public LectureSchedule updateLectureSchedule(
      AuthenticatedAccount actor,
      UUID courseId,
      UUID scheduleId,
      SaveLectureScheduleRequest request) {
    requireManager(actor, courseId);
    LectureSchedule existing =
        store
            .findLectureSchedule(courseId, scheduleId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Lecture schedule not found"));
    ScheduleValues values = normalizeSchedule(request, existing);
    return store
        .updateLectureSchedule(
            courseId,
            scheduleId,
            values.title(),
            values.location(),
            values.dayOfWeek(),
            values.startTime(),
            values.endTime(),
            values.timezone(),
            values.validFrom(),
            values.validUntil())
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Lecture schedule not found"));
  }

  @Transactional
  public void deleteLectureSchedule(
      AuthenticatedAccount actor, UUID courseId, UUID scheduleId) {
    requireManager(actor, courseId);
    if (!store.deleteLectureSchedule(courseId, scheduleId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lecture schedule not found");
    }
  }

  @Transactional(readOnly = true)
  public Items<CourseEventItem> courseEvents(AuthenticatedAccount actor, UUID courseId) {
    requireReader(actor, courseId);
    return new Items<>(store.courseEvents(courseId));
  }

  @Transactional
  public CourseEventItem createCourseEvent(
      AuthenticatedAccount actor, UUID courseId, SaveCourseEventRequest request) {
    requireManager(actor, courseId);
    EventValues values = normalizeEvent(request, null);
    return store.createCourseEvent(
        courseId,
        actor.getUserId(),
        values.kind(),
        values.title(),
        values.description(),
        values.location(),
        values.startsAt(),
        values.endsAt());
  }

  @Transactional
  public CourseEventItem updateCourseEvent(
      AuthenticatedAccount actor,
      UUID courseId,
      UUID eventId,
      SaveCourseEventRequest request) {
    requireManager(actor, courseId);
    CourseEventItem existing =
        store
            .findCourseEvent(courseId, eventId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Course event not found"));
    EventValues values = normalizeEvent(request, existing);
    return store
        .updateCourseEvent(
            courseId,
            eventId,
            values.kind(),
            values.title(),
            values.description(),
            values.location(),
            values.startsAt(),
            values.endsAt())
        .orElseThrow(
            () ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Course event not found"));
  }

  @Transactional
  public void deleteCourseEvent(AuthenticatedAccount actor, UUID courseId, UUID eventId) {
    requireManager(actor, courseId);
    if (!store.deleteCourseEvent(courseId, eventId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Course event not found");
    }
  }

  @Transactional(readOnly = true)
  public Items<AssignmentItem> assignments(AuthenticatedAccount actor, UUID courseId) {
    requireReader(actor, courseId);
    return new Items<>(store.assignments(courseId));
  }

  @Transactional
  public AssignmentItem createAssignment(
      AuthenticatedAccount actor, UUID courseId, SaveAssignmentRequest request) {
    requireManager(actor, courseId);
    AssignmentValues values = normalizeAssignment(request, null);
    return store.createAssignment(
        courseId,
        values.kind(),
        values.title(),
        values.resourceUrl(),
        values.dueAt(),
        values.released());
  }

  @Transactional
  public AssignmentItem updateAssignment(
      AuthenticatedAccount actor,
      UUID courseId,
      UUID resourceId,
      SaveAssignmentRequest request) {
    requireManager(actor, courseId);
    AssignmentItem existing =
        store
            .findAssignment(courseId, resourceId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));
    AssignmentValues values = normalizeAssignment(request, existing);
    return store
        .updateAssignment(
            courseId,
            resourceId,
            values.kind(),
            values.title(),
            values.resourceUrl(),
            values.dueAt(),
            values.released())
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));
  }

  @Transactional
  public void deleteAssignment(
      AuthenticatedAccount actor, UUID courseId, UUID resourceId) {
    requireManager(actor, courseId);
    if (!store.deleteAssignment(courseId, resourceId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found");
    }
  }

  private void requireCourse(UUID courseId) {
    if (courseId == null || classQueries.findCourseTarget(courseId).isEmpty()) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found");
    }
  }

  private void requireManager(AuthenticatedAccount actor, UUID courseId) {
    requireCourse(courseId);
    if (!classQueries.canManageCourse(actor.getUserId(), actor.getRoleCodes(), courseId)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Only class admins can manage class schedule and assignments");
    }
  }

  private void requireReader(AuthenticatedAccount actor, UUID courseId) {
    requireCourse(courseId);
    if (!classQueries.isEnrolled(actor.getUserId(), courseId)
        && !classQueries.canManageCourse(actor.getUserId(), actor.getRoleCodes(), courseId)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You are not enrolled in this class");
    }
  }

  private record ScheduleValues(
      String title,
      String location,
      int dayOfWeek,
      LocalTime startTime,
      LocalTime endTime,
      String timezone,
      LocalDate validFrom,
      LocalDate validUntil) {}

  private ScheduleValues normalizeSchedule(
      SaveLectureScheduleRequest request, LectureSchedule existing) {
    if (request == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Lecture schedule payload is required");
    }
    String title;
    String location;
    int dayOfWeek;
    LocalTime startTime;
    LocalTime endTime;
    String timezone;
    LocalDate validFrom;
    LocalDate validUntil;

    if (existing == null) {
      title =
          normalizeRequired(
              request.title(), 200, "Enter a lecture title up to 200 characters");
      location = normalizeOptional(request.location(), 200, "Location must be 200 characters or fewer");
      if (request.dayOfWeek() == null) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Day of week is required");
      }
      dayOfWeek = validateDayOfWeek(request.dayOfWeek());
      startTime = parseTime(request.startTime(), "Start time is required");
      endTime = parseTime(request.endTime(), "End time is required");
      timezone =
          request.timezone() == null || request.timezone().isBlank()
              ? DEFAULT_TIMEZONE
              : validateZone(request.timezone());
      validFrom =
          request.validFrom() == null
              ? LocalDate.now(ZoneId.of(timezone))
              : request.validFrom();
      validUntil = request.validUntil();
    } else {
      title =
          request.title() == null
              ? existing.title()
              : normalizeRequired(
                  request.title(), 200, "Enter a lecture title up to 200 characters");
      location =
          request.location() == null
              ? existing.location()
              : normalizeOptional(
                  request.location(), 200, "Location must be 200 characters or fewer");
      dayOfWeek =
          request.dayOfWeek() == null
              ? existing.dayOfWeek()
              : validateDayOfWeek(request.dayOfWeek());
      startTime =
          request.startTime() == null
              ? LocalTime.parse(existing.startTime())
              : parseTime(request.startTime(), "Invalid start time");
      endTime =
          request.endTime() == null
              ? LocalTime.parse(existing.endTime())
              : parseTime(request.endTime(), "Invalid end time");
      timezone =
          request.timezone() == null || request.timezone().isBlank()
              ? existing.timezone()
              : validateZone(request.timezone());
      validFrom = request.validFrom() == null ? existing.validFrom() : request.validFrom();
      validUntil = request.validUntil() == null ? existing.validUntil() : request.validUntil();
    }
    if (!endTime.isAfter(startTime)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Lecture end time must be after the start time");
    }
    if (validUntil != null && validUntil.isBefore(validFrom)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Schedule end date must be on or after the start date");
    }
    return new ScheduleValues(
        title, location, dayOfWeek, startTime, endTime, timezone, validFrom, validUntil);
  }

  private record EventValues(
      String kind,
      String title,
      String description,
      String location,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt) {}

  private EventValues normalizeEvent(SaveCourseEventRequest request, CourseEventItem existing) {
    if (request == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Course event payload is required");
    }
    String kind;
    String title;
    String description;
    String location;
    OffsetDateTime startsAt;
    OffsetDateTime endsAt;

    if (existing == null) {
      kind = normalizeOption(request.kind(), EVENT_KINDS, "Event kind must be exam or other");
      title =
          normalizeRequired(request.title(), 200, "Enter an event title up to 200 characters");
      description =
          normalizeOptional(
              request.description(), 4000, "Description must be 4000 characters or fewer");
      location = normalizeOptional(request.location(), 200, "Location must be 200 characters or fewer");
      if (request.startsAt() == null) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event start time is required");
      }
      startsAt = request.startsAt();
      endsAt = request.endsAt();
    } else {
      kind =
          request.kind() == null
              ? existing.kind()
              : normalizeOption(request.kind(), EVENT_KINDS, "Event kind must be exam or other");
      title =
          request.title() == null
              ? existing.title()
              : normalizeRequired(
                  request.title(), 200, "Enter an event title up to 200 characters");
      description =
          request.description() == null
              ? existing.description()
              : normalizeOptional(
                  request.description(), 4000, "Description must be 4000 characters or fewer");
      location =
          request.location() == null
              ? existing.location()
              : normalizeOptional(
                  request.location(), 200, "Location must be 200 characters or fewer");
      startsAt = request.startsAt() == null ? existing.startsAt() : request.startsAt();
      endsAt = request.endsAt() == null ? existing.endsAt() : request.endsAt();
    }
    if (endsAt != null && endsAt.isBefore(startsAt)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Event end time must be after the start time");
    }
    return new EventValues(kind, title, description, location, startsAt, endsAt);
  }

  private record AssignmentValues(
      String kind, String title, String resourceUrl, OffsetDateTime dueAt, boolean released) {}

  private AssignmentValues normalizeAssignment(
      SaveAssignmentRequest request, AssignmentItem existing) {
    if (request == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Assignment payload is required");
    }
    String kind;
    String title;
    String resourceUrl;
    OffsetDateTime dueAt;
    boolean released;

    if (existing == null) {
      kind =
          normalizeOption(request.kind(), ASSIGNMENT_KINDS, "Assignment kind must be sheet or lab");
      title =
          normalizeRequired(request.title(), 300, "Enter an assignment title up to 300 characters");
      resourceUrl =
          normalizeOptional(
              request.resourceUrl(), 2000, "Resource link must be 2000 characters or fewer");
      dueAt = request.dueAt();
      released = request.released() == null || request.released();
    } else {
      kind =
          request.kind() == null
              ? existing.kind()
              : normalizeOption(request.kind(), ASSIGNMENT_KINDS, "Assignment kind must be sheet or lab");
      title =
          request.title() == null
              ? existing.title()
              : normalizeRequired(
                  request.title(), 300, "Enter an assignment title up to 300 characters");
      resourceUrl =
          request.resourceUrl() == null
              ? existing.resourceUrl()
              : normalizeOptional(
                  request.resourceUrl(), 2000, "Resource link must be 2000 characters or fewer");
      dueAt = request.dueAt() == null ? existing.dueAt() : request.dueAt();
      released = request.released() == null ? existing.released() : request.released();
    }
    return new AssignmentValues(kind, title, resourceUrl, dueAt, released);
  }

  private static int validateDayOfWeek(short value) {
    if (value < 1 || value > 7) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Day of week must be between 1 (Monday) and 7 (Sunday)");
    }
    return value;
  }

  private static LocalTime parseTime(String raw, String missingMessage) {
    if (raw == null || raw.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, missingMessage);
    }
    try {
      return LocalTime.parse(raw.strip());
    } catch (DateTimeParseException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Time must use HH:mm format");
    }
  }

  private static String validateZone(String raw) {
    String value = raw.strip();
    try {
      ZoneId.of(value);
      return value;
    } catch (RuntimeException ex) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Time zone must be a valid IANA time zone");
    }
  }

  private static String normalizeOption(String raw, Set<String> allowed, String message) {
    String value = raw == null ? "" : raw.strip().toLowerCase();
    if (!allowed.contains(value)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    return value;
  }

  private static String normalizeRequired(String raw, int maxCodePoints, String message) {
    String value = raw == null ? "" : raw.strip();
    if (value.isEmpty() || value.codePointCount(0, value.length()) > maxCodePoints) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    return value;
  }

  private static String normalizeOptional(String raw, int maxCodePoints, String message) {
    if (raw == null) return null;
    String value = raw.strip();
    if (value.isEmpty()) return null;
    if (value.codePointCount(0, value.length()) > maxCodePoints) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    return value;
  }
}
