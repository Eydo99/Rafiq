package com.example.rafiq.dashboard.service;

import com.example.rafiq.dashboard.api.DashboardDtos.CalendarEvent;
import com.example.rafiq.dashboard.api.DashboardDtos.CourseHealth;
import com.example.rafiq.dashboard.api.DashboardDtos.Recommendation;
import com.example.rafiq.dashboard.api.DashboardDtos.StudyMetrics;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Deterministic, explainable dashboard insights. No AI provider is involved: every
 * recommendation comes from a fixed rule over deadlines, progress, and study activity, so
 * results can be reproduced and later swapped for a smarter engine behind the same DTO.
 */
public final class DashboardInsights {
  private static final int MAX_RECOMMENDATIONS = 6;

  private DashboardInsights() {}

  public record Assessment(int progressPercent, String health) {}

  public static Assessment assess(
      int lecturesTotal,
      int lecturesOpened,
      int assignmentsTotal,
      int assignmentsDone,
      int overdueAssignments,
      OffsetDateTime nextDeadlineAt,
      OffsetDateTime now) {
    int total = Math.max(0, lecturesTotal) + Math.max(0, assignmentsTotal);
    int done =
        Math.min(Math.max(0, lecturesOpened), Math.max(0, lecturesTotal))
            + Math.min(Math.max(0, assignmentsDone), Math.max(0, assignmentsTotal));
    int progress = total == 0 ? 0 : (int) Math.round(done * 100.0 / total);

    boolean hasOverdue = overdueAssignments > 0;
    boolean deadlineWithin3 =
        nextDeadlineAt != null
            && now != null
            && !nextDeadlineAt.isAfter(now.plusDays(3));
    boolean deadlineWithin7 =
        nextDeadlineAt != null
            && now != null
            && !nextDeadlineAt.isAfter(now.plusDays(7));

    String health;
    if (hasOverdue || (deadlineWithin3 && progress < 35)) {
      health = "at_risk";
    } else if (progress < 70 || deadlineWithin7) {
      health = "needs_attention";
    } else {
      health = "on_track";
    }
    return new Assessment(progress, health);
  }

  public static List<Recommendation> recommend(
      List<CourseHealth> courses,
      List<CalendarEvent> events,
      StudyMetrics study,
      OffsetDateTime now) {
    List<Recommendation> raw = new ArrayList<>();
    if (events == null) events = List.of();
    if (courses == null) courses = List.of();
    OffsetDateTime safeNow = now == null ? OffsetDateTime.now(ZoneOffset.UTC) : now;
    LocalDate today = safeNow.withOffsetSameInstant(ZoneOffset.UTC).toLocalDate();

    Map<UUID, CourseHealth> courseById = new LinkedHashMap<>();
    for (CourseHealth course : courses) {
      if (course != null && course.id() != null) courseById.put(course.id(), course);
    }

    // 1. Overdue assignments: the single most actionable item.
    for (CalendarEvent event : events) {
      if (!"assignment".equals(event.type())) continue;
      if ("submitted".equals(event.status())) continue;
      if (event.startsAt() == null) continue;
      if (event.startsAt().isBefore(safeNow)) {
        int days = (int) Math.max(1, ChronoUnit.DAYS.between(event.startsAt().toLocalDate(), today));
        raw.add(
            new Recommendation(
                "overdue:" + event.id(),
                "overdue_assignment",
                "high",
                event.courseId(),
                event.courseName(),
                event.resourceId(),
                event.title(),
                event.startsAt(),
                event.startsAt().toLocalDate(),
                days,
                null,
                event.href()));
      }
    }

    // 2. Assignments due in the next three days.
    OffsetDateTime soonCutoff = safeNow.plusDays(3);
    for (CalendarEvent event : events) {
      if (!"assignment".equals(event.type())) continue;
      if ("submitted".equals(event.status()) || "overdue".equals(event.status())) continue;
      if (event.startsAt() == null) continue;
      if (event.startsAt().isBefore(safeNow) || event.startsAt().isAfter(soonCutoff)) continue;
      long days = Math.max(0, ChronoUnit.DAYS.between(today, event.startsAt().toLocalDate()));
      raw.add(
          new Recommendation(
              "due:" + event.id(),
              "due_soon",
              "medium",
              event.courseId(),
              event.courseName(),
              event.resourceId(),
              event.title(),
              event.startsAt(),
              event.startsAt().toLocalDate(),
              (int) days,
              null,
              event.href()));
    }

    // 3. Upcoming exams for courses with low overall progress.
    OffsetDateTime examCutoff = safeNow.plusDays(14);
    for (CalendarEvent event : events) {
      if (!"exam".equals(event.type())) continue;
      if (event.startsAt() == null) continue;
      if (event.startsAt().isBefore(safeNow) || event.startsAt().isAfter(examCutoff)) continue;
      CourseHealth course = courseById.get(event.courseId());
      if (course == null || course.progressPercent() >= 60) continue;
      long days = Math.max(0, ChronoUnit.DAYS.between(today, event.startsAt().toLocalDate()));
      raw.add(
          new Recommendation(
              "exam:" + event.id(),
              "exam_prep",
              days <= 7 ? "high" : "medium",
              event.courseId(),
              event.courseName(),
              event.resourceId(),
              event.title(),
              event.startsAt(),
              event.startsAt().toLocalDate(),
              (int) days,
              null,
              event.href()));
    }

    // 4. Workload imbalance: three or more open deadlines on one day in the next week.
    LocalDate weekEnd = today.plusDays(7);
    Map<LocalDate, List<CalendarEvent>> deadlineDays = new LinkedHashMap<>();
    for (CalendarEvent event : events) {
      if (event == null || event.startsAt() == null) continue;
      if (!"assignment".equals(event.type())
          && !"exam".equals(event.type())
          && !"task".equals(event.type())) {
        continue;
      }
      if (isFinished(event.status())) continue;
      LocalDate date = event.startsAt().toLocalDate();
      if (date.isBefore(today) || date.isAfter(weekEnd)) continue;
      deadlineDays.computeIfAbsent(date, key -> new ArrayList<>()).add(event);
    }
    for (Map.Entry<LocalDate, List<CalendarEvent>> entry : deadlineDays.entrySet()) {
      if (entry.getValue().size() < 3) continue;
      CalendarEvent first = entry.getValue().get(0);
      LocalDate date = entry.getKey();
      long days = Math.max(0, ChronoUnit.DAYS.between(today, date));
      raw.add(
          new Recommendation(
              "workload:" + date,
              "workload_day",
              "high",
              null,
              null,
              null,
              null,
              first.startsAt(),
              date,
              (int) days,
              entry.getValue().size(),
              "/dashboard?tab=planner&view=day&date=" + date));
    }

    // 5. Courses with little lecture progress.
    for (CourseHealth course : courses) {
      if (course == null || course.id() == null) continue;
      if (course.lecturesTotal() < 2) continue;
      if (course.progressPercent() >= 40) continue;
      raw.add(
          new Recommendation(
              "progress:" + course.id(),
              "low_lecture_progress",
              "medium",
              course.id(),
              course.name(),
              null,
              null,
              null,
              null,
              null,
              null,
              "/classes/" + course.id()));
    }

    // 6. No study logged this week.
    if (study != null && study.weekMinutes() == 0) {
      raw.add(
          new Recommendation(
              "study:none",
              "no_study",
              "low",
              null,
              null,
              null,
              null,
              null,
              null,
              null,
              null,
              "/dashboard?tab=planner"));
    }

    // 7. Upcoming deadline but nothing planned on the calendar.
    boolean hasDeadline =
        raw.stream()
            .anyMatch(
                r -> "overdue_assignment".equals(r.kind()) || "due_soon".equals(r.kind()));
    boolean hasPlannedSession = false;
    OffsetDateTime sessionCutoff = safeNow.plusDays(2);
    for (CalendarEvent event : events) {
      if (!"study".equals(event.type())) continue;
      if (event.startsAt() == null) continue;
      if (!event.startsAt().isBefore(safeNow) && !event.startsAt().isAfter(sessionCutoff)) {
        hasPlannedSession = true;
        break;
      }
    }
    if (hasDeadline && !hasPlannedSession) {
      raw.add(
          new Recommendation(
              "plan:next",
              "plan_session",
              "medium",
              null,
              null,
              null,
              null,
              null,
              null,
              null,
              null,
              "/dashboard?tab=planner"));
    }

    Map<String, Recommendation> unique = new LinkedHashMap<>();
    for (Recommendation recommendation : raw) {
      unique.putIfAbsent(recommendation.id(), recommendation);
    }
    return unique.values().stream()
        .sorted(
            Comparator.comparingInt((Recommendation r) -> priorityRank(r.priority()))
                .thenComparing(
                    Recommendation::dueAt,
                    Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Recommendation::id))
        .limit(MAX_RECOMMENDATIONS)
        .toList();
  }

  private static boolean isFinished(String status) {
    return "submitted".equals(status) || "done".equals(status);
  }

  private static int priorityRank(String priority) {
    if ("high".equals(priority)) return 0;
    if ("medium".equals(priority)) return 1;
    return 2;
  }
}
