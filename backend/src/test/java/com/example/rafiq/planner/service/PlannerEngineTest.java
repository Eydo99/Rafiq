package com.example.rafiq.planner.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.rafiq.planner.api.PlannerDtos.AcademicTermDto;
import com.example.rafiq.planner.api.PlannerDtos.AttendanceOverrideDto;
import com.example.rafiq.planner.api.PlannerDtos.FreeSlotDto;
import com.example.rafiq.planner.api.PlannerDtos.PersonalEventDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerEventDto;
import com.example.rafiq.planner.api.PlannerDtos.SessionExceptionDto;
import com.example.rafiq.planner.api.PlannerDtos.SuggestionsResponseDto;
import com.example.rafiq.planner.api.PlannerDtos.TermBlackoutDto;
import com.example.rafiq.planner.api.PlannerDtos.TimetableDto;
import com.example.rafiq.planner.service.PlannerEngine.CollisionPassResult;
import com.example.rafiq.planner.service.PlannerEngine.NoteFlags;
import com.example.rafiq.planner.service.PlannerEngine.SeriesBundle;
import com.example.rafiq.planner.service.PlannerEngine.SeriesVersionRow;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlannerEngineTest {
  private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

  @Test
  void appliesOddEvenWeekPatternsBlackoutsRamadanTimingsAndMidTermVersions() {
    UUID seriesId = UUID.randomUUID();
    UUID courseId = UUID.randomUUID();
    UUID classId = UUID.randomUUID();
    UUID termId = UUID.randomUUID();

    // Term starts Sat 2026-02-07; week 1 = Feb 7..13 (odd), week 2 = Feb 14..20 (even),
    // week 3 = Feb 21..27 (odd, holiday on Feb 21), week 5 = Mar 7..13 (odd, Ramadan alt timing + v2)
    TermBlackoutDto holiday =
        new TermBlackoutDto(
            UUID.randomUUID(),
            termId,
            LocalDate.of(2026, 2, 21),
            LocalDate.of(2026, 2, 21),
            "holiday",
            "Holiday",
            0,
            100,
            null);
    TermBlackoutDto ramadan =
        new TermBlackoutDto(
            UUID.randomUUID(),
            termId,
            LocalDate.of(2026, 3, 1),
            LocalDate.of(2026, 3, 20),
            "alt_timing",
            "Ramadan Timings",
            60, // shift +60 min (09:00 -> 10:00)
            50, // 50% duration (120 min -> 60 min)
            null);
    AcademicTermDto term =
        new AcademicTermDto(
            termId,
            classId,
            "Spring 2026",
            LocalDate.of(2026, 2, 7),
            LocalDate.of(2026, 5, 30),
            (short) 6,
            "Africa/Cairo",
            true,
            List.of(holiday, ramadan));

    SeriesVersionRow v1 =
        new SeriesVersionRow(
            seriesId,
            1,
            LocalDate.of(2026, 2, 7),
            LocalDate.of(2026, 2, 28),
            "lab",
            "Physics Lab",
            "Eng. Omar",
            "Bldg 1",
            "Lab A",
            null,
            6, // Saturday
            LocalTime.of(9, 0),
            LocalTime.of(11, 0),
            CAIRO,
            "odd",
            null,
            null,
            null);
    SeriesVersionRow v2 =
        new SeriesVersionRow(
            seriesId,
            2,
            LocalDate.of(2026, 3, 1),
            null,
            "lab",
            "Physics Lab",
            "Eng. Omar",
            "Bldg 2",
            "Lab B",
            null,
            6, // Saturday
            LocalTime.of(9, 0),
            LocalTime.of(11, 0),
            CAIRO,
            "odd",
            null,
            null,
            null);

    SeriesBundle bundle =
        new SeriesBundle(
            seriesId,
            courseId,
            "Physics",
            "PHY101",
            classId,
            "CSED 28",
            "published",
            LocalDate.of(2026, 2, 7),
            LocalDate.of(2026, 3, 15),
            List.of(v2, v1),
            List.of(),
            term);

    List<PlannerEventDto> expanded =
        PlannerEngine.expandClassSeries(
            List.of(bundle),
            List.of(),
            null,
            OffsetDateTime.parse("2026-02-01T00:00:00Z"),
            OffsetDateTime.parse("2026-03-16T23:59:59Z"),
            false);

    // Week 1 (Feb 7) included; Week 2 (Feb 14) skipped (even); Week 3 (Feb 21) skipped (holiday);
    // Week 4 (Feb 28) skipped (even); Week 5 (Mar 7) included with v2 room + Ramadan timing!
    assertEquals(2, expanded.size());
    PlannerEventDto first = expanded.get(0);
    assertEquals("session:" + seriesId + ":2026-02-07", first.occurrenceKey());
    assertTrue(first.location().contains("Lab A"));
    assertEquals(9, first.startsAt().atZoneSameInstant(CAIRO).getHour());

    PlannerEventDto fifthWeek = expanded.get(1);
    assertEquals("session:" + seriesId + ":2026-03-07", fifthWeek.occurrenceKey());
    assertTrue(fifthWeek.location().contains("Lab B"));
    // Shifted +60m to 10:00 and scaled 50% of 120m -> 60m (10:00..11:00 Cairo)
    assertEquals(10, fifthWeek.startsAt().atZoneSameInstant(CAIRO).getHour());
    assertEquals(11, fifthWeek.endsAt().atZoneSameInstant(CAIRO).getHour());
  }

  @Test
  void movedOccurrencePreservesOccurrenceKeyNotesAndMovedAfterSkipFlag() {
    UUID seriesId = UUID.randomUUID();
    UUID courseId = UUID.randomUUID();
    LocalDate origDate = LocalDate.of(2026, 4, 11); // Saturday
    LocalDate movedDate = LocalDate.of(2026, 4, 13); // Monday

    SeriesVersionRow v1 =
        new SeriesVersionRow(
            seriesId,
            1,
            LocalDate.of(2026, 4, 1),
            null,
            "section",
            "DB Section",
            "Eng. Sara",
            "Hall 2",
            "R4",
            null,
            6,
            LocalTime.of(10, 0),
            LocalTime.of(11, 30),
            CAIRO,
            "all",
            null,
            null,
            null);

    OffsetDateTime skipCreated = OffsetDateTime.parse("2026-04-05T10:00:00Z");
    OffsetDateTime moveUpdated = OffsetDateTime.parse("2026-04-08T10:00:00Z");

    SessionExceptionDto moveEx =
        new SessionExceptionDto(
            UUID.randomUUID(),
            seriesId,
            origDate,
            "move",
            movedDate,
            "14:00",
            "15:30",
            "Hall 9",
            "R9",
            null,
            null,
            "Room maintenance",
            moveUpdated);

    AttendanceOverrideDto skip =
        new AttendanceOverrideDto(
            UUID.randomUUID(),
            seriesId,
            "occurrence",
            origDate,
            "skip",
            null,
            "Work shift",
            skipCreated);

    SeriesBundle bundle =
        new SeriesBundle(
            seriesId,
            courseId,
            "Database",
            "CSE310",
            null,
            null,
            "published",
            LocalDate.of(2026, 4, 10),
            LocalDate.of(2026, 4, 15),
            List.of(v1),
            List.of(moveEx),
            null);

    List<PlannerEventDto> raw =
        PlannerEngine.expandClassSeries(
            List.of(bundle),
            List.of(skip),
            null,
            OffsetDateTime.parse("2026-04-10T00:00:00Z"),
            OffsetDateTime.parse("2026-04-16T00:00:00Z"),
            false);

    assertEquals(1, raw.size());
    String expectedKey = "session:" + seriesId + ":2026-04-11";
    assertEquals(expectedKey, raw.get(0).occurrenceKey());
    assertEquals(movedDate, raw.get(0).startsAt().atZoneSameInstant(CAIRO).toLocalDate());
    assertTrue(raw.get(0).skipped());
    assertTrue(raw.get(0).movedAfterSkip());

    CollisionPassResult decorated =
        PlannerEngine.runCollisionAndNotePass(
            raw,
            Set.of(),
            Map.of(expectedKey, new NoteFlags(true, true, 2)),
            15,
            List.of());
    assertTrue(decorated.events().get(0).hasClassNote());
    assertTrue(decorated.events().get(0).hasMyNote());
  }

  @Test
  void collisionSweepHandlesTouchingEdgesHardSoftSeveritiesAndAcknowledgements() {
    TimetableDto workTt =
        new TimetableDto(
            UUID.randomUUID(),
            "Work",
            "#b45309",
            "briefcase",
            "work",
            false,
            true,
            (short) 80,
            false,
            null,
            "/ics/work.ics",
            (short) 1);
    TimetableDto studyTt =
        new TimetableDto(
            UUID.randomUUID(),
            "Study",
            "#1d4ed8",
            "book",
            "study",
            false,
            true,
            (short) 50,
            false,
            null,
            "/ics/study.ics",
            (short) 2);

    PersonalEventDto shift1 =
        new PersonalEventDto(
            UUID.randomUUID(),
            workTt.id(),
            "Work",
            "Shift A",
            null,
            "Office",
            OffsetDateTime.parse("2026-05-02T08:00:00Z"),
            OffsetDateTime.parse("2026-05-02T10:00:00Z"),
            "UTC",
            false,
            null,
            null,
            "fixed",
            null,
            null,
            null,
            null,
            List.of());
    // Touching edge 10:00..11:00 at same location -> MUST NOT collide
    PersonalEventDto shiftTouching =
        new PersonalEventDto(
            UUID.randomUUID(),
            workTt.id(),
            "Work",
            "Shift Touching",
            null,
            "Office",
            OffsetDateTime.parse("2026-05-02T10:00:00Z"),
            OffsetDateTime.parse("2026-05-02T11:00:00Z"),
            "UTC",
            false,
            null,
            null,
            "fixed",
            null,
            null,
            null,
            null,
            List.of());
    // Overlapping fixed event 09:00..10:30 -> HARD collision with Shift A & Shift Touching
    PersonalEventDto fixedClash =
        new PersonalEventDto(
            UUID.randomUUID(),
            workTt.id(),
            "Work",
            "Fixed Lecture",
            null,
            "Hall 1",
            OffsetDateTime.parse("2026-05-02T09:00:00Z"),
            OffsetDateTime.parse("2026-05-02T10:00:00Z"),
            "UTC",
            false,
            null,
            null,
            "fixed",
            null,
            null,
            null,
            null,
            List.of());
    // Overlapping flexible study 14:00..15:30 vs fixed 14:30..16:00 -> SOFT collision
    PersonalEventDto flexStudy =
        new PersonalEventDto(
            UUID.randomUUID(),
            studyTt.id(),
            "Study",
            "Flex Study",
            null,
            null,
            OffsetDateTime.parse("2026-05-02T14:00:00Z"),
            OffsetDateTime.parse("2026-05-02T15:30:00Z"),
            "UTC",
            false,
            null,
            null,
            "flexible",
            null,
            null,
            null,
            null,
            List.of());
    PersonalEventDto afternoonFixed =
        new PersonalEventDto(
            UUID.randomUUID(),
            workTt.id(),
            "Work",
            "Afternoon Call",
            null,
            null,
            OffsetDateTime.parse("2026-05-02T14:30:00Z"),
            OffsetDateTime.parse("2026-05-02T16:00:00Z"),
            "UTC",
            false,
            null,
            null,
            "fixed",
            null,
            null,
            null,
            null,
            List.of());

    OffsetDateTime from = OffsetDateTime.parse("2026-05-02T00:00:00Z");
    OffsetDateTime to = OffsetDateTime.parse("2026-05-02T23:59:59Z");
    List<PlannerEventDto> expanded =
        PlannerEngine.expandPersonalEvents(
            List.of(shift1, shiftTouching, fixedClash, flexStudy, afternoonFixed),
            Map.of(workTt.id(), workTt, studyTt.id(), studyTt),
            from,
            to);

    List<FreeSlotDto> free =
        PlannerEngine.findFreeSlots(expanded, from, to, 60, 8, 22, ZoneId.of("UTC"));

    CollisionPassResult pass1 =
        PlannerEngine.runCollisionAndNotePass(expanded, Set.of(), Map.of(), 0, free);
    // Only 2 clashes: (Shift A vs Fixed Lecture -> hard) and (Flex Study vs Afternoon Call -> soft).
    // Touching 10:00 boundary produces 0 clash!
    assertEquals(2, pass1.collisions().size());
    assertTrue(pass1.collisions().stream().anyMatch(c -> "hard".equals(c.severity())));
    assertTrue(pass1.collisions().stream().anyMatch(c -> "soft".equals(c.severity())));

    // Acknowledging the hard clash removes it
    String ackPair = pass1.collisions().get(0).id();
    CollisionPassResult pass2 =
        PlannerEngine.runCollisionAndNotePass(expanded, Set.of(ackPair), Map.of(), 0, free);
    assertEquals(1, pass2.collisions().size());
  }

  @Test
  void capsRRuleExpansionAndGeneratesOptInSuggestionsAndIcs() {
    UUID ttId = UUID.randomUUID();
    TimetableDto tt =
        new TimetableDto(
            ttId,
            "Personal",
            "#6d28d9",
            "sparkles",
            "personal",
            false,
            true,
            (short) 30,
            false,
            null,
            "/ics/p.ics",
            (short) 1);
    PersonalEventDto dailyForever =
        new PersonalEventDto(
            UUID.randomUUID(),
            ttId,
            "Personal",
            "Daily Habit",
            null,
            "Home",
            OffsetDateTime.parse("2026-01-01T07:00:00Z"),
            OffsetDateTime.parse("2026-01-01T07:30:00Z"),
            "UTC",
            false,
            "FREQ=DAILY;INTERVAL=1",
            null,
            "fixed",
            null,
            null,
            null,
            null,
            List.of());

    List<PlannerEventDto> capped =
        PlannerEngine.expandPersonalEvents(
            List.of(dailyForever),
            Map.of(ttId, tt),
            OffsetDateTime.parse("2026-01-01T00:00:00Z"),
            OffsetDateTime.parse("2029-01-01T00:00:00Z"));
    assertEquals(PlannerEngine.MAX_OCCURRENCES_PER_SLOT, capped.size());

    String ics = PlannerEngine.toIcs("Rafiq Personal", capped.subList(0, 2));
    assertTrue(ics.contains("BEGIN:VCALENDAR"));
    assertTrue(ics.contains("SUMMARY:Daily Habit"));
    assertFalse(ics.isBlank());

    SuggestionsResponseDto sug =
        PlannerEngine.generateStudySuggestions(
            List.of(),
            List.of(
                new FreeSlotDto(
                    OffsetDateTime.parse("2026-05-03T12:00:00Z"),
                    OffsetDateTime.parse("2026-05-03T15:00:00Z"),
                    180)),
            300,
            60,
            OffsetDateTime.parse("2026-05-03T09:00:00Z"));
    assertFalse(sug.items().isEmpty());
  }
}
