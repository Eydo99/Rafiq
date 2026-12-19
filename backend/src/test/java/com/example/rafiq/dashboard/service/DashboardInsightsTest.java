package com.example.rafiq.dashboard.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.rafiq.dashboard.api.DashboardDtos.CalendarEvent;
import com.example.rafiq.dashboard.api.DashboardDtos.CourseHealth;
import com.example.rafiq.dashboard.api.DashboardDtos.DailyStudy;
import com.example.rafiq.dashboard.api.DashboardDtos.Recommendation;
import com.example.rafiq.dashboard.api.DashboardDtos.StudyMetrics;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DashboardInsightsTest {
  @Test
  void assessmentMarksOverdueAndUpcomingLowProgressAsAtRisk() {
    OffsetDateTime now = OffsetDateTime.parse("2026-02-10T12:00:00Z");

    DashboardInsights.Assessment overdue =
        DashboardInsights.assess(4, 1, 4, 1, 1, now.plusDays(5), now);
    assertEquals(25, overdue.progressPercent());
    assertEquals("at_risk", overdue.health());

    DashboardInsights.Assessment upcoming =
        DashboardInsights.assess(4, 1, 4, 1, 0, now.plusDays(2), now);
    assertEquals("at_risk", upcoming.health());

    DashboardInsights.Assessment onTrack =
        DashboardInsights.assess(4, 4, 4, 3, 0, now.plusDays(20), now);
    assertEquals(88, onTrack.progressPercent());
    assertEquals("on_track", onTrack.health());
  }

  @Test
  void recommendationsAreDeterministicAndExplainable() {
    OffsetDateTime now = OffsetDateTime.parse("2026-02-10T12:00:00Z");
    UUID courseId = UUID.randomUUID();
    UUID resourceId = UUID.randomUUID();
    CourseHealth course =
        new CourseHealth(
            courseId,
            "Algorithms",
            "CSE301",
            "active",
            4,
            1,
            4,
            1,
            25,
            "at_risk",
            true,
            now.plusDays(2),
            "Sheet 1");
    CalendarEvent overdue =
        new CalendarEvent(
            "assignment:" + resourceId,
            "assignment",
            "Sheet 1",
            courseId,
            "Algorithms",
            "CSE301",
            now.minusDays(1),
            null,
            false,
            null,
            "overdue",
            "/classes/" + courseId + "?tab=resources",
            resourceId,
            null,
            null,
            null);
    CalendarEvent exam =
        new CalendarEvent(
            "event:" + UUID.randomUUID(),
            "exam",
            "Midterm",
            courseId,
            "Algorithms",
            "CSE301",
            now.plusDays(4),
            null,
            false,
            "Hall B",
            "scheduled",
            "/classes/" + courseId + "?tab=resources",
            null,
            null,
            null,
            UUID.randomUUID());
    StudyMetrics study =
        new StudyMetrics(
            0,
            0,
            300,
            0,
            0,
            0,
            List.of(new DailyStudy(LocalDate.of(2026, 2, 10), 0)));

    List<Recommendation> recommendations =
        DashboardInsights.recommend(List.of(course), List.of(overdue, exam), study, now);

    assertTrue(recommendations.stream().anyMatch(r -> r.kind().equals("overdue_assignment")));
    assertEquals("overdue_assignment", recommendations.get(0).kind());
    assertEquals("high", recommendations.get(0).priority());
    assertTrue(recommendations.stream().anyMatch(r -> r.kind().equals("exam_prep")));
    assertTrue(recommendations.stream().anyMatch(r -> r.kind().equals("no_study")));
    assertTrue(recommendations.stream().anyMatch(r -> r.kind().equals("plan_session")));
  }
}
