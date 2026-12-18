package com.example.rafiq.dashboard.service;

import com.example.rafiq.dashboard.api.DashboardDtos.CalendarEvent;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Deterministic expansion of class-admin lecture schedules into calendar events.
 *
 * <p>Each schedule row is a weekly recurrence (day of week + local time range) valid for a
 * date range in the course's time zone. Students never own copies of lectures: their
 * calendar is derived from these rows plus their enrolled courses.
 */
public final class CalendarExpander {
  private static final int MAX_OCCURRENCES_PER_SLOT = 500;
  private static final ZoneId FALLBACK_ZONE = ZoneId.of("Africa/Cairo");

  private CalendarExpander() {}

  public record LectureSlot(
      UUID scheduleId,
      UUID courseId,
      String courseName,
      String courseCode,
      String title,
      String location,
      int dayOfWeek,
      LocalTime startTime,
      LocalTime endTime,
      ZoneId timezone,
      LocalDate validFrom,
      LocalDate validUntil) {}

  public static List<CalendarEvent> expand(
      List<LectureSlot> slots, OffsetDateTime from, OffsetDateTime to) {
    List<CalendarEvent> events = new ArrayList<>();
    if (slots == null || from == null || to == null || to.isBefore(from)) {
      return events;
    }
    for (LectureSlot slot : slots) {
      if (slot == null) continue;
      ZoneId zone = safeZone(slot.timezone());
      LocalDate windowStart = from.atZoneSameInstant(zone).toLocalDate().minusDays(1);
      LocalDate windowEnd = to.atZoneSameInstant(zone).toLocalDate().plusDays(1);

      LocalDate start = windowStart;
      if (slot.validFrom() != null && slot.validFrom().isAfter(start)) {
        start = slot.validFrom();
      }
      LocalDate end = windowEnd;
      if (slot.validUntil() != null && slot.validUntil().isBefore(end)) {
        end = slot.validUntil();
      }
      if (start == null || end == null || end.isBefore(start)) continue;
      // Guard against an unbounded validity range flooding the calendar.
      long spanDays = ChronoUnit.DAYS.between(start, end);
      if (spanDays > 3660) {
        end = start.plusDays(3660);
      }

      int produced = 0;
      for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
        if (date.getDayOfWeek().getValue() != slot.dayOfWeek()) continue;
        ZonedDateTime localStart = ZonedDateTime.of(date, slot.startTime(), zone);
        OffsetDateTime startsAt = localStart.toOffsetDateTime();
        if (startsAt.isBefore(from) || startsAt.isAfter(to)) continue;
        OffsetDateTime endsAt =
            ZonedDateTime.of(date, slot.endTime(), zone).toOffsetDateTime();
        String id = "lecture:" + slot.scheduleId() + ":" + date;
        events.add(
            new CalendarEvent(
                id,
                "lecture",
                slot.title(),
                slot.courseId(),
                slot.courseName(),
                slot.courseCode(),
                startsAt,
                endsAt,
                false,
                slot.location(),
                "scheduled",
                "/classes/" + slot.courseId(),
                null,
                null,
                slot.scheduleId(),
                null));
        if (++produced >= MAX_OCCURRENCES_PER_SLOT) break;
      }
    }
    return dedupeAndSort(events);
  }

  public static List<CalendarEvent> dedupeAndSort(List<CalendarEvent> events) {
    Map<String, CalendarEvent> unique = new LinkedHashMap<>();
    if (events != null) {
      for (CalendarEvent event : events) {
        if (event == null || event.id() == null) continue;
        unique.putIfAbsent(event.id(), event);
      }
    }
    List<CalendarEvent> sorted = new ArrayList<>(unique.values());
    sorted.sort(
        Comparator.comparing(CalendarEvent::startsAt, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(CalendarEvent::id));
    return sorted;
  }

  public static List<CalendarEvent> filterTypes(
      List<CalendarEvent> events, Set<String> types) {
    if (types == null || types.isEmpty()) return events;
    return events.stream().filter(event -> types.contains(event.type())).toList();
  }

  public static ZoneId safeZone(ZoneId zone) {
    if (zone != null) {
      try {
        return zone;
      } catch (RuntimeException ignored) {
        // fall through to the default zone
      }
    }
    return FALLBACK_ZONE;
  }

  public static ZoneId safeZone(String zoneId) {
    if (zoneId == null || zoneId.isBlank()) return FALLBACK_ZONE;
    try {
      return ZoneId.of(zoneId.strip());
    } catch (RuntimeException ex) {
      return FALLBACK_ZONE;
    }
  }
}
