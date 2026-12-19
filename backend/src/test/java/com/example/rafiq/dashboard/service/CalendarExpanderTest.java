package com.example.rafiq.dashboard.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.rafiq.dashboard.api.DashboardDtos.CalendarEvent;
import com.example.rafiq.dashboard.service.CalendarExpander.LectureSlot;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CalendarExpanderTest {
  private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

  @Test
  void expandsWeeklyRecurrenceWithinValidityWindowAndTimezone() {
    UUID scheduleId = UUID.randomUUID();
    UUID courseId = UUID.randomUUID();
    LectureSlot slot =
        new LectureSlot(
            scheduleId,
            courseId,
            "Algorithms",
            "CSE301",
            "Algorithms Lecture",
            "Hall A",
            1,
            LocalTime.of(9, 0),
            LocalTime.of(10, 30),
            CAIRO,
            LocalDate.of(2026, 1, 5),
            LocalDate.of(2026, 1, 19));

    List<CalendarEvent> events =
        CalendarExpander.expand(
            List.of(slot),
            OffsetDateTime.parse("2026-01-01T00:00:00Z"),
            OffsetDateTime.parse("2026-01-31T23:59:59Z"));

    assertEquals(3, events.size());
    assertEquals(
        List.of("2026-01-05", "2026-01-12", "2026-01-19"),
        events.stream().map(event -> event.id().substring(event.id().length() - 10)).toList());
    CalendarEvent first = events.get(0);
    assertEquals("lecture", first.type());
    assertEquals("Algorithms Lecture", first.title());
    assertEquals("Hall A", first.location());
    assertTrue(first.startsAt().isEqual(OffsetDateTime.parse("2026-01-05T07:00:00Z")));
    assertTrue(first.endsAt().isEqual(OffsetDateTime.parse("2026-01-05T08:30:00Z")));
    assertEquals(scheduleId, first.scheduleId());
    assertTrue(events.get(2).startsAt().isEqual(OffsetDateTime.parse("2026-01-19T07:00:00Z")));
  }

  @Test
  void scheduleChangeReplacesOldOccurrencesWithNewRow() {
    UUID courseId = UUID.randomUUID();
    LectureSlot oldSlot =
        new LectureSlot(
            UUID.randomUUID(),
            courseId,
            "Algorithms",
            "CSE301",
            "Old lecture",
            "Hall A",
            1,
            LocalTime.of(9, 0),
            LocalTime.of(10, 0),
            CAIRO,
            LocalDate.of(2026, 1, 5),
            LocalDate.of(2026, 1, 11));
    LectureSlot newSlot =
        new LectureSlot(
            UUID.randomUUID(),
            courseId,
            "Algorithms",
            "CSE301",
            "New lecture",
            "Hall B",
            1,
            LocalTime.of(11, 0),
            LocalTime.of(12, 0),
            CAIRO,
            LocalDate.of(2026, 1, 12),
            null);

    List<CalendarEvent> events =
        CalendarExpander.expand(
            List.of(oldSlot, newSlot),
            OffsetDateTime.parse("2026-01-01T00:00:00Z"),
            OffsetDateTime.parse("2026-01-20T23:59:59Z"));

    assertEquals(3, events.size());
    assertEquals("Old lecture", events.get(0).title());
    assertEquals("2026-01-05", events.get(0).startsAt().atZoneSameInstant(CAIRO).toLocalDate().toString());
    assertEquals("New lecture", events.get(1).title());
    assertEquals("2026-01-12", events.get(1).startsAt().atZoneSameInstant(CAIRO).toLocalDate().toString());
    assertEquals("New lecture", events.get(2).title());
    assertEquals("2026-01-19", events.get(2).startsAt().atZoneSameInstant(CAIRO).toLocalDate().toString());
  }

  @Test
  void skipsOccurrencesOutsideRequestedWindowAndDeduplicatesById() {
    UUID slotId = UUID.randomUUID();
    UUID courseId = UUID.randomUUID();
    LectureSlot slot =
        new LectureSlot(
            slotId,
            courseId,
            "Physics",
            "PHY101",
            "Physics",
            null,
            3,
            LocalTime.of(8, 0),
            LocalTime.of(9, 0),
            CAIRO,
            LocalDate.of(2026, 1, 1),
            null);

    OffsetDateTime from = OffsetDateTime.parse("2026-01-12T00:00:00Z");
    OffsetDateTime to = OffsetDateTime.parse("2026-01-18T23:59:59Z");
    List<CalendarEvent> events =
        CalendarExpander.expand(List.of(slot, slot), from, to);

    assertEquals(1, events.size());
    assertEquals(
        "2026-01-14",
        events.get(0).startsAt().withOffsetSameInstant(ZoneOffset.UTC).toLocalDate().toString());
    assertTrue(CalendarExpander.safeZone("Not/AZone").getId().equals("Africa/Cairo"));
  }
}
