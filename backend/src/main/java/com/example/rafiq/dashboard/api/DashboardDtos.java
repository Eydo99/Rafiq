package com.example.rafiq.dashboard.api;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class DashboardDtos {
  private DashboardDtos() {}

  public record Items<T>(List<T> items) {}

  public record CourseHealth(
      UUID id,
      String name,
      String code,
      String status,
      int lecturesTotal,
      int lecturesOpened,
      int assignmentsTotal,
      int assignmentsDone,
      int progressPercent,
      String health,
      boolean canManage,
      OffsetDateTime nextDeadlineAt,
      String nextDeadlineTitle) {}

  public record CourseOptionDto(
      UUID id, String name, String code, String status, boolean canManage) {}

  public record ActivityItem(
      String id,
      String type,
      String title,
      UUID courseId,
      String courseName,
      String href,
      OffsetDateTime occurredAt) {}

  public record DailyStudy(LocalDate date, int minutes) {}

  public record StudyMetrics(
      int todayMinutes,
      int weekMinutes,
      int weeklyGoalMinutes,
      int streakDays,
      int activeDaysThisWeek,
      int sessionsThisWeek,
      List<DailyStudy> daily) {}

  public record WeeklySummary(
      int studyMinutes,
      int previousStudyMinutes,
      int sessions,
      int tasksCompleted,
      int assignmentsSubmitted,
      int activityCount) {}

  public record CalendarEvent(
      String id,
      String type,
      String title,
      UUID courseId,
      String courseName,
      String courseCode,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      boolean allDay,
      String location,
      String status,
      String href,
      UUID resourceId,
      UUID taskId,
      UUID scheduleId,
      UUID eventId) {}

  public record Briefing(
      List<CalendarEvent> todayLectures,
      List<CalendarEvent> dueToday,
      List<CalendarEvent> upcomingDeadlines,
      List<CalendarEvent> plannedSessions) {}

  public record Recommendation(
      String id,
      String kind,
      String priority,
      UUID courseId,
      String courseName,
      UUID resourceId,
      String resourceTitle,
      OffsetDateTime dueAt,
      LocalDate date,
      Integer days,
      Integer count,
      String href) {}

  public record DashboardOverview(
      String displayName,
      List<CourseHealth> courses,
      List<ActivityItem> recentActivity,
      StudyMetrics study,
      List<CalendarEvent> upcoming,
      WeeklySummary weeklySummary,
      Briefing briefing,
      List<Recommendation> recommendations) {}

  public record Task(
      UUID id,
      UUID courseId,
      String courseName,
      String title,
      String notes,
      OffsetDateTime dueAt,
      String priority,
      String status,
      Integer estimatedMinutes,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt) {}

  public record CreateTaskRequest(
      UUID courseId,
      String title,
      String notes,
      OffsetDateTime dueAt,
      String priority,
      Integer estimatedMinutes) {}

  public record UpdateTaskRequest(
      UUID courseId,
      String title,
      String notes,
      OffsetDateTime dueAt,
      String priority,
      String status,
      Integer estimatedMinutes) {}

  public record StudySession(
      UUID id,
      UUID courseId,
      String courseName,
      UUID taskId,
      String title,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      int plannedMinutes,
      Integer actualMinutes,
      String status,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt) {}

  public record CreateStudySessionRequest(
      UUID courseId,
      UUID taskId,
      String title,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      Integer plannedMinutes) {}

  public record UpdateStudySessionRequest(
      UUID courseId,
      UUID taskId,
      String title,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      Integer plannedMinutes,
      Integer actualMinutes,
      String status) {}

  public record StudyGoal(int weeklyMinutes) {}

  public record LectureSchedule(
      UUID id,
      UUID courseId,
      String title,
      String location,
      short dayOfWeek,
      String startTime,
      String endTime,
      String timezone,
      LocalDate validFrom,
      LocalDate validUntil,
      OffsetDateTime updatedAt) {}

  public record SaveLectureScheduleRequest(
      String title,
      String location,
      Short dayOfWeek,
      String startTime,
      String endTime,
      String timezone,
      LocalDate validFrom,
      LocalDate validUntil) {}

  public record CourseEventItem(
      UUID id,
      UUID courseId,
      String kind,
      String title,
      String description,
      String location,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt) {}

  public record SaveCourseEventRequest(
      String kind,
      String title,
      String description,
      String location,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt) {}

  public record AssignmentItem(
      UUID id,
      UUID courseId,
      String kind,
      String title,
      String resourceUrl,
      OffsetDateTime dueAt,
      boolean released) {}

  public record SaveAssignmentRequest(
      String kind,
      String title,
      String resourceUrl,
      OffsetDateTime dueAt,
      Boolean released) {}
}
