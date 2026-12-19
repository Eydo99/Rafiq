package com.example.rafiq.planner.api;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class PlannerDtos {
  private PlannerDtos() {}

  public record Items<T>(List<T> items) {}

  // --- Academic Classes & Leaders ---

  public record ClassLeaderDto(UUID userId, String username, String role) {}

  public record ClassCourseSummaryDto(UUID id, String name, String code, String status) {}

  public record AcademicClassDto(
      UUID id,
      String name,
      String faculty,
      String academicYear,
      String joinCode,
      String status,
      boolean canManage,
      List<ClassLeaderDto> leaders,
      List<ClassCourseSummaryDto> courses,
      AcademicTermDto activeTerm) {}

  public record SaveAcademicClassRequest(
      String name, String faculty, String academicYear, String joinCode, String status) {}

  public record AssignClassLeaderRequest(String usernameOrEmail, UUID userId, String role) {}

  public record AttachCourseRequest(UUID courseId) {}

  // --- Terms & Blackouts ---

  public record TermBlackoutDto(
      UUID id,
      UUID termId,
      LocalDate fromDate,
      LocalDate toDate,
      String kind,
      String label,
      int shiftMinutes,
      int durationScalePct,
      String timeShiftJson) {}

  public record SaveTermBlackoutRequest(
      LocalDate fromDate,
      LocalDate toDate,
      String kind,
      String label,
      Integer shiftMinutes,
      Integer durationScalePct,
      String timeShiftJson) {}

  public record AcademicTermDto(
      UUID id,
      UUID classId,
      String name,
      LocalDate startsOn,
      LocalDate endsOn,
      short weekStartDay,
      String timezone,
      boolean active,
      List<TermBlackoutDto> blackouts) {}

  public record SaveAcademicTermRequest(
      String name,
      LocalDate startsOn,
      LocalDate endsOn,
      Short weekStartDay,
      String timezone,
      Boolean active) {}

  // --- Session Series & Exceptions ---

  public record SessionExceptionDto(
      UUID id,
      UUID seriesId,
      LocalDate originalDate,
      String action,
      LocalDate newDate,
      String newStartTime,
      String newEndTime,
      String newLocation,
      String newRoom,
      String newOnlineUrl,
      String newInstructor,
      String reason,
      OffsetDateTime updatedAt) {}

  public record SaveSessionExceptionRequest(
      LocalDate originalDate,
      String action,
      LocalDate newDate,
      String newStartTime,
      String newEndTime,
      String newLocation,
      String newRoom,
      String newOnlineUrl,
      String newInstructor,
      String reason) {}

  public record SessionSeriesDto(
      UUID id,
      UUID courseId,
      String courseName,
      String courseCode,
      String sessionType,
      String title,
      String instructor,
      String location,
      String room,
      String onlineUrl,
      short dayOfWeek,
      String startTime,
      String endTime,
      String timezone,
      String weekPattern,
      String customWeeks,
      String color,
      String status,
      int version,
      UUID linkedResourceId,
      LocalDate validFrom,
      LocalDate validUntil,
      OffsetDateTime updatedAt,
      List<SessionExceptionDto> exceptions) {}

  public record SaveSessionSeriesRequest(
      String sessionType,
      String title,
      String instructor,
      String location,
      String room,
      String onlineUrl,
      Short dayOfWeek,
      String startTime,
      String endTime,
      String timezone,
      String weekPattern,
      String customWeeks,
      String color,
      String status,
      UUID linkedResourceId,
      LocalDate validFrom,
      LocalDate validUntil,
      LocalDate effectiveFrom) {}

  public record ScheduleImportRequest(
      UUID courseId, String text, String timezone, LocalDate validFrom, LocalDate validUntil) {}

  public record ScheduleImportResult(
      int createdCount, List<SessionSeriesDto> drafts, List<String> warnings) {}

  public record PublishScheduleRequest(UUID courseId) {}

  public record PublishScheduleResult(int publishedCount) {}

  public record CopyScheduleRequest(UUID sourceCourseId, UUID targetCourseId, LocalDate validFrom) {}

  public record ClassConflictDto(
      String kind,
      short dayOfWeek,
      String startTime,
      String endTime,
      UUID seriesAId,
      String seriesATitle,
      String courseAName,
      UUID seriesBId,
      String seriesBTitle,
      String courseBName,
      String detail) {}

  // --- Timetables & Personal Events ---

  public record TimetableDto(
      UUID id,
      String name,
      String color,
      String icon,
      String kind,
      boolean system,
      boolean visible,
      short collisionPriority,
      boolean allowOverlap,
      Integer defaultReminderMin,
      String icsPath,
      short sortOrder) {}

  public record SaveTimetableRequest(
      String name,
      String color,
      String icon,
      String kind,
      Boolean visible,
      Short collisionPriority,
      Boolean allowOverlap,
      Integer defaultReminderMin,
      Short sortOrder) {}

  public record PersonalEventExceptionDto(
      UUID id,
      UUID eventId,
      LocalDate originalDate,
      String action,
      OffsetDateTime newStartsAt,
      OffsetDateTime newEndsAt) {}

  public record SavePersonalEventExceptionRequest(
      LocalDate originalDate,
      String action,
      OffsetDateTime newStartsAt,
      OffsetDateTime newEndsAt) {}

  public record PersonalEventDto(
      UUID id,
      UUID timetableId,
      String timetableName,
      String title,
      String notes,
      String location,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      String timezone,
      boolean allDay,
      String rrule,
      LocalDate rruleUntil,
      String flexibility,
      UUID courseId,
      UUID taskId,
      String color,
      Integer reminderMin,
      List<PersonalEventExceptionDto> exceptions) {}

  public record SavePersonalEventRequest(
      UUID timetableId,
      String title,
      String notes,
      String location,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      String timezone,
      Boolean allDay,
      String rrule,
      LocalDate rruleUntil,
      String flexibility,
      UUID courseId,
      UUID taskId,
      String color,
      Integer reminderMin) {}

  // --- Private Attendance Overrides (Skip / Hide + Use This Time) ---

  public record AttendanceOverrideDto(
      UUID id,
      UUID seriesId,
      String scope,
      LocalDate occurrenceDate,
      String action,
      UUID replacementEventId,
      String reason,
      OffsetDateTime createdAt) {}

  public record SaveAttendanceOverrideRequest(
      String scope, String action, String reason, UUID replacementEventId) {}

  public record UseSkippedTimeRequest(
      UUID timetableId, String title, String location, String flexibility, String notes) {}

  // --- Rich-Text & Checklist Planner Notes ---

  public record PlannerNoteDto(
      UUID id,
      UUID authorId,
      String authorName,
      UUID courseId,
      String visibility,
      String targetType,
      UUID targetId,
      LocalDate occurrenceDate,
      String title,
      String contentHtml,
      String contentJson,
      String plainText,
      String color,
      boolean pinned,
      boolean canEdit,
      OffsetDateTime updatedAt) {}

  public record SavePlannerNoteRequest(
      UUID courseId,
      String visibility,
      String targetType,
      UUID targetId,
      LocalDate occurrenceDate,
      String title,
      String contentHtml,
      String contentJson,
      String plainText,
      String color,
      Boolean pinned) {}

  public record NoteBundleDto(
      List<PlannerNoteDto> classNotes,
      List<PlannerNoteDto> myNotes,
      PlannerNoteDto lastTimeNote) {}

  // --- Unified Layered Calendar, Collisions, Free Time & Smart Suggestions ---

  public record PlannerEventDto(
      String id,
      String occurrenceKey,
      String layer,
      String type,
      String sessionType,
      String title,
      UUID courseId,
      String courseName,
      String courseCode,
      UUID classId,
      String className,
      UUID timetableId,
      String timetableName,
      String color,
      String instructor,
      String location,
      String room,
      String onlineUrl,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      LocalDate originalDate,
      boolean allDay,
      String status,
      String href,
      UUID resourceId,
      UUID taskId,
      UUID seriesId,
      UUID eventId,
      UUID personalEventId,
      boolean skipped,
      String skipScope,
      String skipReason,
      UUID overrideId,
      boolean movedAfterSkip,
      String exceptionAction,
      String exceptionReason,
      boolean hasClassNote,
      boolean hasMyNote,
      int noteCount,
      String collisionGroupId,
      String collisionSeverity,
      boolean editable,
      String flexibility,
      boolean allowOverlap,
      int collisionPriority) {}

  public record CollisionDto(
      String id,
      String groupId,
      String severity,
      String reason,
      String keyA,
      String titleA,
      OffsetDateTime startsAtA,
      OffsetDateTime endsAtA,
      String layerA,
      String keyB,
      String titleB,
      OffsetDateTime startsAtB,
      OffsetDateTime endsAtB,
      String layerB,
      OffsetDateTime suggestedFreeStart,
      OffsetDateTime suggestedFreeEnd) {}

  public record CollisionAckRequest(String keyA, String keyB) {}

  public record FreeSlotDto(OffsetDateTime startsAt, OffsetDateTime endsAt, int minutes) {}

  public record StudySuggestionDto(
      String id,
      String kind,
      String title,
      String reason,
      UUID courseId,
      String courseName,
      UUID resourceId,
      UUID taskId,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      int minutes,
      String priority) {}

  public record SuggestionsResponseDto(
      List<StudySuggestionDto> items,
      int freeMinutesThisWeek,
      int requiredMinutesThisWeek,
      boolean overloaded,
      String overloadSummary) {}

  public record AcceptSuggestionItem(
      String title,
      UUID timetableId,
      UUID courseId,
      UUID taskId,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt) {}

  public record AcceptSuggestionsRequest(List<AcceptSuggestionItem> items) {}

  public record DeadlinesBoardDto(
      List<PlannerEventDto> overdue,
      List<PlannerEventDto> today,
      List<PlannerEventDto> thisWeek,
      List<PlannerEventDto> later) {}

  public record TermWeekLoadDto(
      int weekNumber,
      LocalDate startsOn,
      LocalDate endsOn,
      int sessionsCount,
      int deadlinesCount,
      int examsCount,
      List<String> holidayLabels,
      boolean crunchWeek,
      String loadLevel) {}

  public record PlannerSettingsDto(
      short weekStartDay,
      short dayStartHour,
      short dayEndHour,
      short travelBufferMin,
      String defaultView,
      String activeProfile,
      String profilesJson) {}

  public record SavePlannerSettingsRequest(
      Short weekStartDay,
      Short dayStartHour,
      Short dayEndHour,
      Short travelBufferMin,
      String defaultView,
      String activeProfile,
      String profilesJson) {}

  public record PlannerCalendarResponseDto(
      List<PlannerEventDto> events,
      List<CollisionDto> collisions,
      List<FreeSlotDto> freeSlots,
      List<TimetableDto> timetables,
      PlannerSettingsDto settings) {}
}
