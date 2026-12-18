package com.example.rafiq.planner.service;

import com.example.rafiq.planner.api.PlannerDtos.AcademicTermDto;
import com.example.rafiq.planner.api.PlannerDtos.AttendanceOverrideDto;
import com.example.rafiq.planner.api.PlannerDtos.ClassConflictDto;
import com.example.rafiq.planner.api.PlannerDtos.CollisionDto;
import com.example.rafiq.planner.api.PlannerDtos.FreeSlotDto;
import com.example.rafiq.planner.api.PlannerDtos.PersonalEventDto;
import com.example.rafiq.planner.api.PlannerDtos.PersonalEventExceptionDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerEventDto;
import com.example.rafiq.planner.api.PlannerDtos.SessionExceptionDto;
import com.example.rafiq.planner.api.PlannerDtos.SessionSeriesDto;
import com.example.rafiq.planner.api.PlannerDtos.StudySuggestionDto;
import com.example.rafiq.planner.api.PlannerDtos.SuggestionsResponseDto;
import com.example.rafiq.planner.api.PlannerDtos.TermBlackoutDto;
import com.example.rafiq.planner.api.PlannerDtos.TimetableDto;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Pure deterministic expansion, RRULE evaluation, collision sweep, free-time gap finder,
 * opt-in study suggestion engine, and RFC 5545 ICS formatter for the Rafiq Planner.
 */
public final class PlannerEngine {
  public static final int MAX_OCCURRENCES_PER_SLOT = 500;
  public static final ZoneId DEFAULT_ZONE = ZoneId.of("Africa/Cairo");
  private static final DateTimeFormatter ICS_UTC =
      DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
  private static final DateTimeFormatter ICS_DATE = DateTimeFormatter.BASIC_ISO_DATE;

  private PlannerEngine() {}

  public record SeriesVersionRow(
      UUID seriesId,
      int version,
      LocalDate effectiveFrom,
      LocalDate effectiveUntil,
      String sessionType,
      String title,
      String instructor,
      String location,
      String room,
      String onlineUrl,
      int dayOfWeek,
      LocalTime startTime,
      LocalTime endTime,
      ZoneId timezone,
      String weekPattern,
      String customWeeks,
      String color,
      UUID linkedResourceId) {}

  public record SeriesBundle(
      UUID id,
      UUID courseId,
      String courseName,
      String courseCode,
      UUID classId,
      String className,
      String status,
      LocalDate validFrom,
      LocalDate validUntil,
      List<SeriesVersionRow> versions,
      List<SessionExceptionDto> exceptions,
      AcademicTermDto term) {}

  public record NoteFlags(boolean hasClassNote, boolean hasMyNote, int count) {
    public static final NoteFlags NONE = new NoteFlags(false, false, 0);
  }

  public static ZoneId safeZone(String raw) {
    if (raw == null || raw.isBlank()) return DEFAULT_ZONE;
    try {
      return ZoneId.of(raw.strip());
    } catch (RuntimeException ex) {
      return DEFAULT_ZONE;
    }
  }

  public static List<PlannerEventDto> expandClassSeries(
      List<SeriesBundle> bundles,
      List<AttendanceOverrideDto> overrides,
      TimetableDto collegeTimetable,
      OffsetDateTime from,
      OffsetDateTime to,
      boolean includeDrafts) {
    List<PlannerEventDto> results = new ArrayList<>();
    if (bundles == null || from == null || to == null || to.isBefore(from)) {
      return results;
    }
    if (collegeTimetable != null && !collegeTimetable.visible()) {
      return results;
    }

    Map<UUID, List<AttendanceOverrideDto>> overridesBySeries = new HashMap<>();
    if (overrides != null) {
      for (AttendanceOverrideDto ov : overrides) {
        if (ov != null && ov.seriesId() != null) {
          overridesBySeries.computeIfAbsent(ov.seriesId(), k -> new ArrayList<>()).add(ov);
        }
      }
    }

    UUID timetableId = collegeTimetable != null ? collegeTimetable.id() : null;
    String timetableName = collegeTimetable != null ? collegeTimetable.name() : "College";
    boolean allowOverlap = collegeTimetable != null && collegeTimetable.allowOverlap();
    int priority = collegeTimetable != null ? collegeTimetable.collisionPriority() : 100;
    String fallbackColor = collegeTimetable != null ? collegeTimetable.color() : "#0f766e";

    for (SeriesBundle bundle : bundles) {
      if (bundle == null) continue;
      if (!includeDrafts && !"published".equalsIgnoreCase(bundle.status())) continue;
      if (bundle.versions() == null || bundle.versions().isEmpty()) continue;

      List<SeriesVersionRow> sortedVersions =
          bundle.versions().stream()
              .sorted(Comparator.comparingInt(SeriesVersionRow::version).reversed())
              .toList();
      ZoneId primaryZone =
          sortedVersions.get(0).timezone() != null
              ? sortedVersions.get(0).timezone()
              : DEFAULT_ZONE;

      // Expand a slightly wider date window so moved sessions into [from, to] are included.
      LocalDate windowStart = from.atZoneSameInstant(primaryZone).toLocalDate().minusDays(14);
      LocalDate windowEnd = to.atZoneSameInstant(primaryZone).toLocalDate().plusDays(14);

      LocalDate start = windowStart;
      if (bundle.validFrom() != null && bundle.validFrom().isAfter(start)) {
        start = bundle.validFrom();
      }
      if (bundle.term() != null
          && bundle.term().startsOn() != null
          && bundle.term().startsOn().isAfter(start)) {
        start = bundle.term().startsOn();
      }

      LocalDate end = windowEnd;
      if (bundle.validUntil() != null && bundle.validUntil().isBefore(end)) {
        end = bundle.validUntil();
      }
      if (bundle.term() != null
          && bundle.term().endsOn() != null
          && bundle.term().endsOn().isBefore(end)) {
        end = bundle.term().endsOn();
      }

      if (end.isBefore(start)) continue;
      if (ChronoUnit.DAYS.between(start, end) > 3660) {
        end = start.plusDays(3660);
      }

      Map<LocalDate, SessionExceptionDto> exByDate = new HashMap<>();
      if (bundle.exceptions() != null) {
        for (SessionExceptionDto ex : bundle.exceptions()) {
          if (ex != null && ex.originalDate() != null) {
            exByDate.put(ex.originalDate(), ex);
          }
        }
      }

      LocalDate termAnchor =
          bundle.term() != null && bundle.term().startsOn() != null
              ? bundle.term().startsOn()
              : (bundle.validFrom() != null ? bundle.validFrom() : start);
      int weekStartDay =
          bundle.term() != null && bundle.term().weekStartDay() >= 1
              ? bundle.term().weekStartDay()
              : 6; // Saturday default

      int produced = 0;
      for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
        SeriesVersionRow ver = pickVersionForDate(sortedVersions, date);
        if (ver == null) continue;
        if (date.getDayOfWeek().getValue() != ver.dayOfWeek()) continue;

        if (!matchesWeekPattern(
            date, termAnchor, weekStartDay, ver.weekPattern(), ver.customWeeks())) {
          continue;
        }

        if (isBlackoutNoClassDay(bundle.term(), date)) {
          continue;
        }

        ZoneId zone = ver.timezone() != null ? ver.timezone() : primaryZone;
        LocalTime localStart = ver.startTime();
        LocalTime localEnd = ver.endTime();

        TermBlackoutDto altTiming = findAltTiming(bundle.term(), date);
        if (altTiming != null) {
          long durationMin = Duration.between(localStart, localEnd).toMinutes();
          long scaledDuration =
              Math.max(15, Math.round(durationMin * (altTiming.durationScalePct() / 100.0)));
          localStart = shiftLocalTimeClamped(localStart, altTiming.shiftMinutes());
          localEnd = shiftLocalTimeClamped(localStart, (int) scaledDuration);
          if (!localEnd.isAfter(localStart)) {
            localEnd = LocalTime.of(23, 59);
          }
        }

        SessionExceptionDto ex = exByDate.get(date);
        LocalDate effectiveDate = date;
        String status = "draft".equalsIgnoreCase(bundle.status()) ? "draft" : "scheduled";
        String exAction = null;
        String exReason = null;
        String instructor = ver.instructor();
        String location = ver.location();
        String room = ver.room();
        String onlineUrl = ver.onlineUrl();

        if (ex != null) {
          exAction = ex.action();
          exReason = ex.reason();
          if ("cancel".equalsIgnoreCase(ex.action())) {
            status = "cancelled";
          } else if ("move".equalsIgnoreCase(ex.action())) {
            if (ex.newDate() != null) effectiveDate = ex.newDate();
            if (ex.newStartTime() != null && !ex.newStartTime().isBlank()) {
              localStart = LocalTime.parse(ex.newStartTime());
            }
            if (ex.newEndTime() != null && !ex.newEndTime().isBlank()) {
              localEnd = LocalTime.parse(ex.newEndTime());
            }
          }
          if (ex.newLocation() != null && !ex.newLocation().isBlank()) {
            location = ex.newLocation();
          }
          if (ex.newRoom() != null && !ex.newRoom().isBlank()) {
            room = ex.newRoom();
          }
          if (ex.newOnlineUrl() != null && !ex.newOnlineUrl().isBlank()) {
            onlineUrl = ex.newOnlineUrl();
          }
          if (ex.newInstructor() != null && !ex.newInstructor().isBlank()) {
            instructor = ex.newInstructor();
          }
        }

        OffsetDateTime startsAt = ZonedDateTime.of(effectiveDate, localStart, zone).toOffsetDateTime();
        OffsetDateTime endsAt = ZonedDateTime.of(effectiveDate, localEnd, zone).toOffsetDateTime();
        if (!endsAt.isAfter(startsAt)) {
          endsAt = startsAt.plusMinutes(60);
        }

        if (endsAt.isBefore(from) || startsAt.isAfter(to)) {
          continue;
        }

        AttendanceOverrideDto matchedOverride =
            matchOverride(overridesBySeries.get(bundle.id()), date);
        if (matchedOverride != null && "hide".equalsIgnoreCase(matchedOverride.action())) {
          continue;
        }

        boolean skipped =
            matchedOverride != null && "skip".equalsIgnoreCase(matchedOverride.action());
        if (skipped && !"cancelled".equals(status)) {
          status = "skipped";
        }
        boolean movedAfterSkip =
            skipped
                && ex != null
                && "move".equalsIgnoreCase(ex.action())
                && ex.updatedAt() != null
                && matchedOverride.createdAt() != null
                && ex.updatedAt().isAfter(matchedOverride.createdAt());

        String occurrenceKey = "session:" + bundle.id() + ":" + date;
        String href =
            ver.linkedResourceId() != null
                ? "/resources"
                : "/classes/" + bundle.courseId();
        String color =
            ver.color() != null && !ver.color().isBlank()
                ? ver.color()
                : defaultSessionColor(ver.sessionType(), fallbackColor);

        results.add(
            new PlannerEventDto(
                occurrenceKey,
                occurrenceKey,
                "college",
                ver.sessionType(),
                ver.sessionType(),
                ver.title(),
                bundle.courseId(),
                bundle.courseName(),
                bundle.courseCode(),
                bundle.classId(),
                bundle.className(),
                timetableId,
                timetableName,
                color,
                instructor,
                composeLocation(location, room),
                room,
                onlineUrl,
                startsAt,
                endsAt,
                date,
                false,
                status,
                href,
                ver.linkedResourceId(),
                null,
                bundle.id(),
                null,
                null,
                skipped,
                matchedOverride != null ? matchedOverride.scope() : null,
                matchedOverride != null ? matchedOverride.reason() : null,
                matchedOverride != null ? matchedOverride.id() : null,
                movedAfterSkip,
                exAction,
                exReason,
                false,
                false,
                0,
                null,
                null,
                false,
                "fixed",
                allowOverlap,
                priority));

        if (++produced >= MAX_OCCURRENCES_PER_SLOT) break;
      }
    }

    return results;
  }

  public static List<PlannerEventDto> expandPersonalEvents(
      List<PersonalEventDto> events,
      Map<UUID, TimetableDto> timetablesById,
      OffsetDateTime from,
      OffsetDateTime to) {
    List<PlannerEventDto> expanded = new ArrayList<>();
    if (events == null || from == null || to == null || to.isBefore(from)) {
      return expanded;
    }

    for (PersonalEventDto item : events) {
      if (item == null) continue;
      TimetableDto timetable =
          item.timetableId() != null && timetablesById != null
              ? timetablesById.get(item.timetableId())
              : null;
      if (timetable != null && !timetable.visible()) continue;

      String color =
          item.color() != null && !item.color().isBlank()
              ? item.color()
              : (timetable != null ? timetable.color() : "#2563eb");
      boolean allowOverlap = timetable != null && timetable.allowOverlap();
      int priority = timetable != null ? timetable.collisionPriority() : 50;
      String ttKind = timetable != null ? timetable.kind() : "personal";
      String eventType = "study".equals(ttKind) ? "study" : "personal";
      ZoneId zone = safeZone(item.timezone());

      Map<LocalDate, PersonalEventExceptionDto> exByDate = new HashMap<>();
      if (item.exceptions() != null) {
        for (PersonalEventExceptionDto ex : item.exceptions()) {
          if (ex != null && ex.originalDate() != null) {
            exByDate.put(ex.originalDate(), ex);
          }
        }
      }

      Duration duration = Duration.between(item.startsAt(), item.endsAt());
      if (duration.isNegative() || duration.isZero()) {
        duration = Duration.ofMinutes(60);
      }

      if (item.rrule() == null || item.rrule().isBlank()) {
        LocalDate origDate = item.startsAt().atZoneSameInstant(zone).toLocalDate();
        PersonalEventExceptionDto ex = exByDate.get(origDate);
        if (ex != null && "cancel".equalsIgnoreCase(ex.action())) continue;
        OffsetDateTime st =
            ex != null && "move".equalsIgnoreCase(ex.action()) && ex.newStartsAt() != null
                ? ex.newStartsAt()
                : item.startsAt();
        OffsetDateTime en =
            ex != null && "move".equalsIgnoreCase(ex.action()) && ex.newEndsAt() != null
                ? ex.newEndsAt()
                : item.endsAt();
        if (!en.isBefore(from) && !st.isAfter(to)) {
          String key = "personal:" + item.id() + ":" + origDate;
          expanded.add(
              buildPersonalOccurrence(
                  item, timetable, key, origDate, st, en, eventType, color, allowOverlap, priority));
        }
        continue;
      }

      RRuleSpec spec = parseRRule(item.rrule(), item.rruleUntil());
      ZonedDateTime seedZoned = item.startsAt().atZoneSameInstant(zone);
      LocalDate seedDate = seedZoned.toLocalDate();
      LocalTime seedTime = seedZoned.toLocalTime();
      LocalDate maxDate = to.atZoneSameInstant(zone).toLocalDate().plusDays(1);
      if (spec.until() != null && spec.until().isBefore(maxDate)) {
        maxDate = spec.until();
      }
      if (ChronoUnit.DAYS.between(seedDate, maxDate) > 3660) {
        maxDate = seedDate.plusDays(3660);
      }

      int totalGenerated = 0;
      for (LocalDate cursor = seedDate; !cursor.isAfter(maxDate); cursor = cursor.plusDays(1)) {
        if (!matchesRRuleDate(cursor, seedDate, spec)) continue;
        totalGenerated++;
        if (spec.count() != null && totalGenerated > spec.count()) break;
        if (totalGenerated > MAX_OCCURRENCES_PER_SLOT) break;

        PersonalEventExceptionDto ex = exByDate.get(cursor);
        if (ex != null && "cancel".equalsIgnoreCase(ex.action())) continue;

        OffsetDateTime st;
        OffsetDateTime en;
        if (ex != null && "move".equalsIgnoreCase(ex.action()) && ex.newStartsAt() != null) {
          st = ex.newStartsAt();
          en = ex.newEndsAt() != null ? ex.newEndsAt() : st.plus(duration);
        } else {
          st = ZonedDateTime.of(cursor, seedTime, zone).toOffsetDateTime();
          en = st.plus(duration);
        }

        if (en.isBefore(from) || st.isAfter(to)) continue;
        String key = "personal:" + item.id() + ":" + cursor;
        expanded.add(
            buildPersonalOccurrence(
                item, timetable, key, cursor, st, en, eventType, color, allowOverlap, priority));
      }
    }

    return expanded;
  }

  public record CollisionPassResult(
      List<PlannerEventDto> events, List<CollisionDto> collisions) {}

  public static CollisionPassResult runCollisionAndNotePass(
      List<PlannerEventDto> rawEvents,
      Set<String> acknowledgedPairs,
      Map<String, NoteFlags> noteFlagsByKey,
      int travelBufferMin,
      List<FreeSlotDto> freeSlots) {
    if (rawEvents == null || rawEvents.isEmpty()) {
      return new CollisionPassResult(List.of(), List.of());
    }

    List<PlannerEventDto> sorted =
        rawEvents.stream()
            .filter(Objects::nonNull)
            .sorted(
                Comparator.comparing(
                        PlannerEventDto::startsAt, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(PlannerEventDto::id))
            .toList();

    Set<String> acks = acknowledgedPairs != null ? acknowledgedPairs : Set.of();
    List<CollisionDto> collisions = new ArrayList<>();
    Map<String, String> groupByEventKey = new HashMap<>();
    Map<String, String> severityByEventKey = new HashMap<>();

    // Collect timed active events eligible for overlap checks
    List<PlannerEventDto> timed =
        sorted.stream()
            .filter(e -> !e.allDay())
            .filter(e -> !e.skipped())
            .filter(e -> !"cancelled".equalsIgnoreCase(e.status()))
            .filter(e -> !"done".equalsIgnoreCase(e.status()))
            .filter(e -> !"submitted".equalsIgnoreCase(e.status()))
            .filter(e -> e.startsAt() != null && e.endsAt() != null && e.endsAt().isAfter(e.startsAt()))
            .filter(e -> !e.allowOverlap())
            .toList();

    int groupCounter = 1;
    for (int i = 0; i < timed.size(); i++) {
      PlannerEventDto a = timed.get(i);
      for (int j = i + 1; j < timed.size(); j++) {
        PlannerEventDto b = timed.get(j);
        // Sorted by startsAt: once b starts way after a ends + travelBuffer, break early!
        long gapMinutes = Duration.between(a.endsAt(), b.startsAt()).toMinutes();
        if (gapMinutes > Math.max(0, travelBufferMin)) {
          break;
        }
        String pairKey = canonicalPairKey(a.occurrenceKey(), b.occurrenceKey());
        if (acks.contains(pairKey)) continue;

        boolean overlaps = a.startsAt().isBefore(b.endsAt()) && b.startsAt().isBefore(a.endsAt());
        if (overlaps) {
          String severity =
              ("flexible".equalsIgnoreCase(a.flexibility())
                      || "flexible".equalsIgnoreCase(b.flexibility()))
                  ? "soft"
                  : "hard";
          String groupId =
              groupByEventKey.containsKey(a.occurrenceKey())
                  ? groupByEventKey.get(a.occurrenceKey())
                  : "clash-" + (groupCounter++);
          groupByEventKey.put(a.occurrenceKey(), groupId);
          groupByEventKey.put(b.occurrenceKey(), groupId);
          mergeSeverity(severityByEventKey, a.occurrenceKey(), severity);
          mergeSeverity(severityByEventKey, b.occurrenceKey(), severity);

          PlannerEventDto movable =
              "flexible".equalsIgnoreCase(b.flexibility())
                  ? b
                  : ("flexible".equalsIgnoreCase(a.flexibility())
                      ? a
                      : (b.editable() ? b : a));
          long neededMin =
              Math.max(30, Duration.between(movable.startsAt(), movable.endsAt()).toMinutes());
          FreeSlotDto nextFree = pickNextFreeSlot(freeSlots, movable.startsAt(), (int) neededMin);

          collisions.add(
              new CollisionDto(
                  pairKey,
                  groupId,
                  severity,
                  "hard".equals(severity)
                      ? "Overlapping fixed commitments"
                      : "Overlaps with a flexible block",
                  a.occurrenceKey(),
                  a.title(),
                  a.startsAt(),
                  a.endsAt(),
                  a.layer(),
                  b.occurrenceKey(),
                  b.title(),
                  b.startsAt(),
                  b.endsAt(),
                  b.layer(),
                  nextFree != null ? nextFree.startsAt() : null,
                  nextFree != null ? nextFree.startsAt().plusMinutes(neededMin) : null));
        } else if (travelBufferMin > 0
            && gapMinutes >= 0
            && gapMinutes < travelBufferMin
            && hasDistinctLocations(a.location(), b.location())
            && a.startsAt().toLocalDate().equals(b.startsAt().toLocalDate())) {
          String groupId = "travel-" + (groupCounter++);
          mergeSeverity(severityByEventKey, a.occurrenceKey(), "info");
          mergeSeverity(severityByEventKey, b.occurrenceKey(), "info");
          collisions.add(
              new CollisionDto(
                  pairKey,
                  groupId,
                  "info",
                  "Less than " + travelBufferMin + " min between different locations",
                  a.occurrenceKey(),
                  a.title(),
                  a.startsAt(),
                  a.endsAt(),
                  a.layer(),
                  b.occurrenceKey(),
                  b.title(),
                  b.startsAt(),
                  b.endsAt(),
                  b.layer(),
                  null,
                  null));
        }
      }
    }

    // Decorate events with note flags and collision group/severity
    List<PlannerEventDto> decorated = new ArrayList<>(sorted.size());
    for (PlannerEventDto ev : sorted) {
      NoteFlags flags = resolveNoteFlags(ev, noteFlagsByKey);
      String groupId = groupByEventKey.get(ev.occurrenceKey());
      String severity = severityByEventKey.get(ev.occurrenceKey());
      decorated.add(
          new PlannerEventDto(
              ev.id(),
              ev.occurrenceKey(),
              ev.layer(),
              ev.type(),
              ev.sessionType(),
              ev.title(),
              ev.courseId(),
              ev.courseName(),
              ev.courseCode(),
              ev.classId(),
              ev.className(),
              ev.timetableId(),
              ev.timetableName(),
              ev.color(),
              ev.instructor(),
              ev.location(),
              ev.room(),
              ev.onlineUrl(),
              ev.startsAt(),
              ev.endsAt(),
              ev.originalDate(),
              ev.allDay(),
              ev.status(),
              ev.href(),
              ev.resourceId(),
              ev.taskId(),
              ev.seriesId(),
              ev.eventId(),
              ev.personalEventId(),
              ev.skipped(),
              ev.skipScope(),
              ev.skipReason(),
              ev.overrideId(),
              ev.movedAfterSkip(),
              ev.exceptionAction(),
              ev.exceptionReason(),
              flags.hasClassNote(),
              flags.hasMyNote(),
              flags.count(),
              groupId,
              severity,
              ev.editable(),
              ev.flexibility(),
              ev.allowOverlap(),
              ev.collisionPriority()));
    }

    return new CollisionPassResult(decorated, collisions);
  }

  public static List<FreeSlotDto> findFreeSlots(
      List<PlannerEventDto> events,
      OffsetDateTime from,
      OffsetDateTime to,
      int minMinutes,
      int dayStartHour,
      int dayEndHour,
      ZoneId zone) {
    List<FreeSlotDto> slots = new ArrayList<>();
    if (from == null || to == null || to.isBefore(from)) return slots;
    ZoneId safe = zone != null ? zone : DEFAULT_ZONE;
    int minLen = Math.max(15, minMinutes);
    int startH = Math.max(0, Math.min(22, dayStartHour));
    int endH = Math.max(startH + 1, Math.min(24, dayEndHour));

    List<PlannerEventDto> busy =
        events == null
            ? List.of()
            : events.stream()
                .filter(Objects::nonNull)
                .filter(e -> !e.allDay() && !e.skipped())
                .filter(e -> !"cancelled".equalsIgnoreCase(e.status()))
                .filter(e -> e.startsAt() != null && e.endsAt() != null && e.endsAt().isAfter(e.startsAt()))
                .sorted(Comparator.comparing(PlannerEventDto::startsAt))
                .toList();

    LocalDate firstDay = from.atZoneSameInstant(safe).toLocalDate();
    LocalDate lastDay = to.atZoneSameInstant(safe).toLocalDate();
    long span = ChronoUnit.DAYS.between(firstDay, lastDay);
    if (span > 62) lastDay = firstDay.plusDays(62);

    for (LocalDate day = firstDay; !day.isAfter(lastDay); day = day.plusDays(1)) {
      OffsetDateTime dayOpen =
          ZonedDateTime.of(day, LocalTime.of(startH, 0), safe).toOffsetDateTime();
      OffsetDateTime dayClose =
          endH == 24
              ? ZonedDateTime.of(day.plusDays(1), LocalTime.MIDNIGHT, safe).toOffsetDateTime()
              : ZonedDateTime.of(day, LocalTime.of(endH, 0), safe).toOffsetDateTime();

      if (dayClose.isBefore(from) || dayOpen.isAfter(to)) continue;
      OffsetDateTime cursor = dayOpen.isBefore(from) ? from : dayOpen;
      OffsetDateTime limit = dayClose.isAfter(to) ? to : dayClose;

      for (PlannerEventDto ev : busy) {
        if (!ev.endsAt().isAfter(cursor)) continue;
        if (!ev.startsAt().isBefore(limit)) break;
        if (ev.startsAt().isAfter(cursor)) {
          long gap = Duration.between(cursor, ev.startsAt()).toMinutes();
          if (gap >= minLen) {
            slots.add(new FreeSlotDto(cursor, ev.startsAt(), (int) gap));
          }
        }
        if (ev.endsAt().isAfter(cursor)) {
          cursor = ev.endsAt();
        }
        if (!cursor.isBefore(limit)) break;
      }

      if (cursor.isBefore(limit)) {
        long gap = Duration.between(cursor, limit).toMinutes();
        if (gap >= minLen) {
          slots.add(new FreeSlotDto(cursor, limit, (int) gap));
        }
      }
    }
    return slots;
  }

  public static SuggestionsResponseDto generateStudySuggestions(
      List<PlannerEventDto> events,
      List<FreeSlotDto> freeSlots,
      int weeklyGoalMinutes,
      int completedOrPlannedStudyMinutes,
      OffsetDateTime now) {
    List<FreeSlotDto> available =
        freeSlots == null
            ? new ArrayList<>()
            : new ArrayList<>(
                freeSlots.stream().filter(s -> !s.endsAt().isBefore(now)).toList());
    int totalFreeMinutes = available.stream().mapToInt(FreeSlotDto::minutes).sum();

    List<PlannerEventDto> upcomingTargets =
        events == null
            ? List.of()
            : events.stream()
                .filter(Objects::nonNull)
                .filter(
                    e ->
                        "assignment".equals(e.type())
                            || "exam".equals(e.type())
                            || "task".equals(e.type()))
                .filter(e -> !"submitted".equalsIgnoreCase(e.status()) && !"done".equalsIgnoreCase(e.status()))
                .filter(e -> e.startsAt() != null && !e.startsAt().isBefore(now.minusDays(1)))
                .sorted(Comparator.comparing(PlannerEventDto::startsAt))
                .toList();

    List<StudySuggestionDto> suggestions = new ArrayList<>();
    int requiredMinutes = Math.max(0, weeklyGoalMinutes - completedOrPlannedStudyMinutes);
    int slotIdx = 0;
    OffsetDateTime slotCursor = available.isEmpty() ? null : available.get(0).startsAt();

    for (PlannerEventDto target : upcomingTargets) {
      int blockMin = "exam".equals(target.type()) ? 120 : 90;
      requiredMinutes += blockMin;
      while (slotIdx < available.size()) {
        FreeSlotDto slot = available.get(slotIdx);
        OffsetDateTime candidateStart =
            slotCursor != null && slotCursor.isAfter(slot.startsAt()) ? slotCursor : slot.startsAt();
        if (candidateStart.isBefore(now)) candidateStart = now.plusMinutes(15).withSecond(0).withNano(0);
        long rem = Duration.between(candidateStart, slot.endsAt()).toMinutes();
        if (rem >= 45) {
          int allocated = (int) Math.min(blockMin, rem);
          OffsetDateTime candidateEnd = candidateStart.plusMinutes(allocated);
          if (target.startsAt() != null && candidateStart.isAfter(target.startsAt())) {
            break;
          }
          String kind = "exam".equals(target.type()) ? "exam_prep" : "deadline_prep";
          String priority =
              target.startsAt() != null && target.startsAt().isBefore(now.plusDays(2))
                  ? "high"
                  : "medium";
          suggestions.add(
              new StudySuggestionDto(
                  "suggest:" + target.id() + ":" + candidateStart.toEpochSecond(),
                  kind,
                  ("exam".equals(target.type()) ? "Prep: " : "Work on: ") + target.title(),
                  target.courseName() != null
                      ? "Suggested free block before " + target.courseName() + " deadline"
                      : "Suggested free block before due time",
                  target.courseId(),
                  target.courseName(),
                  target.resourceId(),
                  target.taskId(),
                  candidateStart,
                  candidateEnd,
                  allocated,
                  priority));
          slotCursor = candidateEnd.plusMinutes(15);
          break;
        } else {
          slotIdx++;
          slotCursor = slotIdx < available.size() ? available.get(slotIdx).startsAt() : null;
        }
      }
      if (suggestions.size() >= 6) break;
    }

    // Fill weekly study goal if there's still a deficit and free slots remain
    int deficit = weeklyGoalMinutes - completedOrPlannedStudyMinutes;
    while (deficit > 30 && suggestions.size() < 6 && slotIdx < available.size()) {
      FreeSlotDto slot = available.get(slotIdx);
      OffsetDateTime candidateStart =
          slotCursor != null && slotCursor.isAfter(slot.startsAt()) ? slotCursor : slot.startsAt();
      if (candidateStart.isBefore(now)) candidateStart = now.plusMinutes(15).withSecond(0).withNano(0);
      long rem = Duration.between(candidateStart, slot.endsAt()).toMinutes();
      if (rem >= 45) {
        int allocated = (int) Math.min(Math.min(90, deficit), rem);
        OffsetDateTime candidateEnd = candidateStart.plusMinutes(allocated);
        suggestions.add(
            new StudySuggestionDto(
                "suggest:goal:" + candidateStart.toEpochSecond(),
                "goal_fill",
                "Focused review session",
                "Keeps you on pace for your weekly study goal",
                null,
                null,
                null,
                null,
                candidateStart,
                candidateEnd,
                allocated,
                "low"));
        deficit -= allocated;
        slotCursor = candidateEnd.plusMinutes(15);
      } else {
        slotIdx++;
        slotCursor = slotIdx < available.size() ? available.get(slotIdx).startsAt() : null;
      }
    }

    boolean overloaded = requiredMinutes > totalFreeMinutes && requiredMinutes > 0;
    String overloadSummary =
        overloaded
            ? "Estimated work ("
                + (requiredMinutes / 60)
                + "h) exceeds open daytime gaps ("
                + (totalFreeMinutes / 60)
                + "h). Tackle the nearest exam/sheet first and shrink or defer lower-priority tasks."
            : null;

    return new SuggestionsResponseDto(
        suggestions, totalFreeMinutes, requiredMinutes, overloaded, overloadSummary);
  }

  public static List<ClassConflictDto> detectLeaderClassConflicts(List<SessionSeriesDto> series) {
    List<ClassConflictDto> conflicts = new ArrayList<>();
    if (series == null || series.size() < 2) return conflicts;

    for (int i = 0; i < series.size(); i++) {
      SessionSeriesDto a = series.get(i);
      for (int j = i + 1; j < series.size(); j++) {
        SessionSeriesDto b = series.get(j);
        if (a.dayOfWeek() != b.dayOfWeek()) continue;
        LocalTime startA = LocalTime.parse(a.startTime());
        LocalTime endA = LocalTime.parse(a.endTime());
        LocalTime startB = LocalTime.parse(b.startTime());
        LocalTime endB = LocalTime.parse(b.endTime());
        if (!(startA.isBefore(endB) && startB.isBefore(endA))) continue;
        if (!weekPatternsCanOverlap(a.weekPattern(), b.weekPattern())) continue;

        LocalTime overlapStart = startA.isAfter(startB) ? startA : startB;
        LocalTime overlapEnd = endA.isBefore(endB) ? endA : endB;

        if (sameNonBlank(a.room(), b.room()) || sameNonBlank(a.location(), b.location())) {
          String place = nonBlankOr(a.room(), a.location());
          conflicts.add(
              new ClassConflictDto(
                  "room_double_booked",
                  a.dayOfWeek(),
                  overlapStart.toString(),
                  overlapEnd.toString(),
                  a.id(),
                  a.title(),
                  a.courseName(),
                  b.id(),
                  b.title(),
                  b.courseName(),
                  "Room/location \"" + place + "\" is booked twice"));
        } else if (sameNonBlank(a.instructor(), b.instructor())) {
          conflicts.add(
              new ClassConflictDto(
                  "instructor_double_booked",
                  a.dayOfWeek(),
                  overlapStart.toString(),
                  overlapEnd.toString(),
                  a.id(),
                  a.title(),
                  a.courseName(),
                  b.id(),
                  b.title(),
                  b.courseName(),
                  "Instructor \"" + a.instructor() + "\" is scheduled in two slots at once"));
        } else {
          conflicts.add(
              new ClassConflictDto(
                  "course_overlap",
                  a.dayOfWeek(),
                  overlapStart.toString(),
                  overlapEnd.toString(),
                  a.id(),
                  a.title(),
                  a.courseName(),
                  b.id(),
                  b.title(),
                  b.courseName(),
                  "Two class sessions overlap in the same academic class"));
        }
      }
    }
    return conflicts;
  }

  public static String toIcs(String calendarName, List<PlannerEventDto> events) {
    StringBuilder sb = new StringBuilder();
    sb.append("BEGIN:VCALENDAR\r\n");
    sb.append("VERSION:2.0\r\n");
    sb.append("PRODID:-//Rafiq//Academic Planner//EN\r\n");
    sb.append("CALSCALE:GREGORIAN\r\n");
    sb.append("METHOD:PUBLISH\r\n");
    sb.append("X-WR-CALNAME:").append(escapeIcs(calendarName)).append("\r\n");

    String stamp = OffsetDateTime.now(ZoneOffset.UTC).format(ICS_UTC);
    if (events != null) {
      for (PlannerEventDto ev : events) {
        if (ev == null || ev.startsAt() == null) continue;
        if (ev.skipped() || "cancelled".equalsIgnoreCase(ev.status())) continue;
        sb.append("BEGIN:VEVENT\r\n");
        sb.append("UID:").append(escapeIcs(ev.occurrenceKey())).append("@rafiq.app\r\n");
        sb.append("DTSTAMP:").append(stamp).append("\r\n");
        if (ev.allDay()) {
          LocalDate d = ev.startsAt().toLocalDate();
          sb.append("DTSTART;VALUE=DATE:").append(d.format(ICS_DATE)).append("\r\n");
          sb.append("DTEND;VALUE=DATE:").append(d.plusDays(1).format(ICS_DATE)).append("\r\n");
        } else {
          OffsetDateTime end = ev.endsAt() != null ? ev.endsAt() : ev.startsAt().plusMinutes(45);
          sb.append("DTSTART:")
              .append(ev.startsAt().withOffsetSameInstant(ZoneOffset.UTC).format(ICS_UTC))
              .append("\r\n");
          sb.append("DTEND:")
              .append(end.withOffsetSameInstant(ZoneOffset.UTC).format(ICS_UTC))
              .append("\r\n");
        }
        String summary =
            ev.courseCode() != null && !ev.courseCode().isBlank()
                ? "[" + ev.courseCode() + "] " + ev.title()
                : ev.title();
        sb.append("SUMMARY:").append(escapeIcs(summary)).append("\r\n");
        if (ev.location() != null && !ev.location().isBlank()) {
          sb.append("LOCATION:").append(escapeIcs(ev.location())).append("\r\n");
        }
        sb.append("END:VEVENT\r\n");
      }
    }
    sb.append("END:VCALENDAR\r\n");
    return sb.toString();
  }

  public static String canonicalPairKey(String a, String b) {
    String left = a == null ? "" : a;
    String right = b == null ? "" : b;
    return left.compareTo(right) <= 0 ? left + "|" + right : right + "|" + left;
  }

  public static String[] canonicalOrderedPair(String a, String b) {
    String left = a == null ? "" : a.strip();
    String right = b == null ? "" : b.strip();
    return left.compareTo(right) <= 0 ? new String[] {left, right} : new String[] {right, left};
  }

  // --- Internal helpers ---

  private static SeriesVersionRow pickVersionForDate(
      List<SeriesVersionRow> descendingVersions, LocalDate date) {
    for (SeriesVersionRow v : descendingVersions) {
      boolean afterStart = v.effectiveFrom() == null || !date.isBefore(v.effectiveFrom());
      boolean beforeEnd = v.effectiveUntil() == null || !date.isAfter(v.effectiveUntil());
      if (afterStart && beforeEnd) {
        return v;
      }
    }
    return null;
  }

  public static boolean matchesWeekPattern(
      LocalDate date,
      LocalDate anchorDate,
      int weekStartDay,
      String pattern,
      String customWeeks) {
    if (pattern == null || pattern.isBlank() || "all".equalsIgnoreCase(pattern)) {
      return true;
    }
    LocalDate anchorWeekStart = startOfCustomWeek(anchorDate, weekStartDay);
    LocalDate dateWeekStart = startOfCustomWeek(date, weekStartDay);
    long weeksBetween = Math.floorDiv(ChronoUnit.DAYS.between(anchorWeekStart, dateWeekStart), 7);
    int weekNumber = (int) weeksBetween + 1;
    if (weekNumber < 1) return false;

    String norm = pattern.strip().toLowerCase(Locale.ROOT);
    return switch (norm) {
      case "odd" -> (weekNumber % 2) == 1;
      case "even" -> (weekNumber % 2) == 0;
      case "custom" -> parseCustomWeeks(customWeeks).contains(weekNumber);
      default -> true;
    };
  }

  public static LocalDate startOfCustomWeek(LocalDate date, int weekStartDay) {
    int targetDow = (weekStartDay >= 1 && weekStartDay <= 7) ? weekStartDay : 6;
    int currentDow = date.getDayOfWeek().getValue();
    int diff = (currentDow - targetDow + 7) % 7;
    return date.minusDays(diff);
  }

  private static Set<Integer> parseCustomWeeks(String raw) {
    if (raw == null || raw.isBlank()) return Set.of();
    Set<Integer> result = new HashSet<>();
    for (String part : raw.split("[,;\\s]+")) {
      if (part.isBlank()) continue;
      try {
        int val = Integer.parseInt(part.strip());
        if (val >= 1 && val <= 60) result.add(val);
      } catch (NumberFormatException ignored) {
        // skip invalid token
      }
    }
    return result;
  }

  private static boolean isBlackoutNoClassDay(AcademicTermDto term, LocalDate date) {
    if (term == null || term.blackouts() == null) return false;
    for (TermBlackoutDto b : term.blackouts()) {
      if (b == null || b.fromDate() == null || b.toDate() == null) continue;
      if ("alt_timing".equalsIgnoreCase(b.kind())) continue;
      if (!date.isBefore(b.fromDate()) && !date.isAfter(b.toDate())) {
        return true;
      }
    }
    return false;
  }

  private static TermBlackoutDto findAltTiming(AcademicTermDto term, LocalDate date) {
    if (term == null || term.blackouts() == null) return null;
    for (TermBlackoutDto b : term.blackouts()) {
      if (b == null || b.fromDate() == null || b.toDate() == null) continue;
      if ("alt_timing".equalsIgnoreCase(b.kind())
          && !date.isBefore(b.fromDate())
          && !date.isAfter(b.toDate())) {
        return b;
      }
    }
    return null;
  }

  private static LocalTime shiftLocalTimeClamped(LocalTime base, int deltaMinutes) {
    int total = base.getHour() * 60 + base.getMinute() + deltaMinutes;
    int clamped = Math.max(0, Math.min(23 * 60 + 59, total));
    return LocalTime.of(clamped / 60, clamped % 60);
  }

  private static AttendanceOverrideDto matchOverride(
      List<AttendanceOverrideDto> list, LocalDate occurrenceDate) {
    if (list == null || list.isEmpty()) return null;
    // Exact single-occurrence override takes highest precedence, then following, then series
    for (AttendanceOverrideDto ov : list) {
      if ("occurrence".equalsIgnoreCase(ov.scope())
          && occurrenceDate.equals(ov.occurrenceDate())) {
        return ov;
      }
    }
    AttendanceOverrideDto bestFollowing = null;
    for (AttendanceOverrideDto ov : list) {
      if ("following".equalsIgnoreCase(ov.scope())
          && ov.occurrenceDate() != null
          && !occurrenceDate.isBefore(ov.occurrenceDate())) {
        if (bestFollowing == null || ov.occurrenceDate().isAfter(bestFollowing.occurrenceDate())) {
          bestFollowing = ov;
        }
      }
    }
    if (bestFollowing != null) return bestFollowing;
    for (AttendanceOverrideDto ov : list) {
      if ("series".equalsIgnoreCase(ov.scope())) {
        return ov;
      }
    }
    return null;
  }

  private static PlannerEventDto buildPersonalOccurrence(
      PersonalEventDto item,
      TimetableDto timetable,
      String key,
      LocalDate origDate,
      OffsetDateTime st,
      OffsetDateTime en,
      String eventType,
      String color,
      boolean allowOverlap,
      int priority) {
    return new PlannerEventDto(
        key,
        key,
        "personal",
        eventType,
        null,
        item.title(),
        item.courseId(),
        null,
        null,
        null,
        null,
        item.timetableId(),
        timetable != null ? timetable.name() : item.timetableName(),
        color,
        null,
        item.location(),
        null,
        null,
        st,
        en,
        origDate,
        item.allDay(),
        "scheduled",
        null,
        null,
        item.taskId(),
        null,
        null,
        item.id(),
        false,
        null,
        null,
        null,
        false,
        null,
        null,
        false,
        item.notes() != null && !item.notes().isBlank(),
        item.notes() != null && !item.notes().isBlank() ? 1 : 0,
        null,
        null,
        true,
        item.flexibility() != null ? item.flexibility() : "fixed",
        allowOverlap,
        priority);
  }

  private record RRuleSpec(
      String freq, int interval, Set<DayOfWeek> byDays, Integer count, LocalDate until) {}

  private static RRuleSpec parseRRule(String raw, LocalDate fallbackUntil) {
    String freq = "WEEKLY";
    int interval = 1;
    Set<DayOfWeek> byDays = new LinkedHashSet<>();
    Integer count = null;
    LocalDate until = fallbackUntil;

    for (String token : raw.split(";")) {
      int eq = token.indexOf('=');
      if (eq <= 0) continue;
      String k = token.substring(0, eq).strip().toUpperCase(Locale.ROOT);
      String v = token.substring(eq + 1).strip().toUpperCase(Locale.ROOT);
      switch (k) {
        case "FREQ" -> freq = v;
        case "INTERVAL" -> {
          try {
            interval = Math.max(1, Math.min(52, Integer.parseInt(v)));
          } catch (NumberFormatException ignored) {
          }
        }
        case "COUNT" -> {
          try {
            count = Math.max(1, Math.min(MAX_OCCURRENCES_PER_SLOT, Integer.parseInt(v)));
          } catch (NumberFormatException ignored) {
          }
        }
        case "UNTIL" -> {
          try {
            if (v.length() >= 8) {
              String digits = v.replace("-", "");
              until =
                  LocalDate.of(
                      Integer.parseInt(digits.substring(0, 4)),
                      Integer.parseInt(digits.substring(4, 6)),
                      Integer.parseInt(digits.substring(6, 8)));
            }
          } catch (RuntimeException ignored) {
          }
        }
        case "BYDAY" -> {
          for (String code : v.split(",")) {
            DayOfWeek dow = parseIcsDay(code.strip());
            if (dow != null) byDays.add(dow);
          }
        }
        default -> {}
      }
    }
    return new RRuleSpec(freq, interval, byDays, count, until);
  }

  private static DayOfWeek parseIcsDay(String code) {
    return switch (code) {
      case "MO" -> DayOfWeek.MONDAY;
      case "TU" -> DayOfWeek.TUESDAY;
      case "WE" -> DayOfWeek.WEDNESDAY;
      case "TH" -> DayOfWeek.THURSDAY;
      case "FR" -> DayOfWeek.FRIDAY;
      case "SA" -> DayOfWeek.SATURDAY;
      case "SU" -> DayOfWeek.SUNDAY;
      default -> null;
    };
  }

  private static boolean matchesRRuleDate(LocalDate cursor, LocalDate seed, RRuleSpec spec) {
    long days = ChronoUnit.DAYS.between(seed, cursor);
    if (days < 0) return false;
    if ("DAILY".equals(spec.freq())) {
      return (days % spec.interval()) == 0;
    }
    // Default WEEKLY
    Set<DayOfWeek> targetDays =
        spec.byDays().isEmpty() ? Set.of(seed.getDayOfWeek()) : spec.byDays();
    if (!targetDays.contains(cursor.getDayOfWeek())) return false;
    LocalDate seedWeek = startOfCustomWeek(seed, 6);
    LocalDate cursorWeek = startOfCustomWeek(cursor, 6);
    long weeks = Math.floorDiv(ChronoUnit.DAYS.between(seedWeek, cursorWeek), 7);
    return weeks >= 0 && (weeks % spec.interval()) == 0;
  }

  private static void mergeSeverity(Map<String, String> map, String key, String candidate) {
    String existing = map.get(key);
    if (existing == null || severityRank(candidate) > severityRank(existing)) {
      map.put(key, candidate);
    }
  }

  private static int severityRank(String s) {
    return switch (s == null ? "" : s) {
      case "hard" -> 3;
      case "soft" -> 2;
      case "info" -> 1;
      default -> 0;
    };
  }

  private static FreeSlotDto pickNextFreeSlot(
      List<FreeSlotDto> freeSlots, OffsetDateTime after, int minMinutes) {
    if (freeSlots == null || after == null) return null;
    for (FreeSlotDto slot : freeSlots) {
      if (slot == null) continue;
      OffsetDateTime start = slot.startsAt().isBefore(after) ? after : slot.startsAt();
      if (Duration.between(start, slot.endsAt()).toMinutes() >= minMinutes) {
        return new FreeSlotDto(start, slot.endsAt(), (int) Duration.between(start, slot.endsAt()).toMinutes());
      }
    }
    return null;
  }

  private static NoteFlags resolveNoteFlags(
      PlannerEventDto ev, Map<String, NoteFlags> noteFlagsByKey) {
    if (noteFlagsByKey == null || noteFlagsByKey.isEmpty()) {
      return new NoteFlags(ev.hasClassNote(), ev.hasMyNote(), ev.noteCount());
    }
    NoteFlags occ = noteFlagsByKey.getOrDefault(ev.occurrenceKey(), NoteFlags.NONE);
    NoteFlags series =
        ev.seriesId() != null
            ? noteFlagsByKey.getOrDefault("series:" + ev.seriesId(), NoteFlags.NONE)
            : NoteFlags.NONE;
    boolean hasClass = ev.hasClassNote() || occ.hasClassNote() || series.hasClassNote();
    boolean hasMy = ev.hasMyNote() || occ.hasMyNote() || series.hasMyNote();
    int total = ev.noteCount() + occ.count() + series.count();
    return new NoteFlags(hasClass, hasMy, total);
  }

  private static boolean hasDistinctLocations(String a, String b) {
    if (a == null || a.isBlank() || b == null || b.isBlank()) return false;
    return !a.strip().equalsIgnoreCase(b.strip());
  }

  private static boolean sameNonBlank(String a, String b) {
    if (a == null || a.isBlank() || b == null || b.isBlank()) return false;
    return a.strip().equalsIgnoreCase(b.strip());
  }

  private static String nonBlankOr(String a, String b) {
    return (a != null && !a.isBlank()) ? a.strip() : (b != null ? b.strip() : "");
  }

  private static boolean weekPatternsCanOverlap(String a, String b) {
    String pa = a == null ? "all" : a.strip().toLowerCase(Locale.ROOT);
    String pb = b == null ? "all" : b.strip().toLowerCase(Locale.ROOT);
    if ("odd".equals(pa) && "even".equals(pb)) return false;
    if ("even".equals(pa) && "odd".equals(pb)) return false;
    return true;
  }

  private static String composeLocation(String location, String room) {
    boolean hasLoc = location != null && !location.isBlank();
    boolean hasRoom = room != null && !room.isBlank();
    if (hasLoc && hasRoom && !location.strip().equalsIgnoreCase(room.strip())) {
      return location.strip() + " · " + room.strip();
    }
    if (hasLoc) return location.strip();
    if (hasRoom) return room.strip();
    return null;
  }

  private static String defaultSessionColor(String sessionType, String fallback) {
    if (sessionType == null) return fallback;
    return switch (sessionType.toLowerCase(Locale.ROOT)) {
      case "lecture" -> "#0f766e";
      case "section" -> "#b45309";
      case "lab" -> "#991b1b";
      case "tutorial" -> "#1d4ed8";
      case "seminar" -> "#6d28d9";
      default -> fallback;
    };
  }

  private static String escapeIcs(String raw) {
    if (raw == null) return "";
    return raw.replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n");
  }
}
