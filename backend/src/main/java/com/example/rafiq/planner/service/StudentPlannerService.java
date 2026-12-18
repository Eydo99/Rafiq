package com.example.rafiq.planner.service;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.planner.api.PlannerDtos.DeadlinesBoardDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerCalendarResponseDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerEventDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerSettingsDto;
import com.example.rafiq.planner.api.PlannerDtos.SavePlannerSettingsRequest;
import com.example.rafiq.planner.api.PlannerDtos.TimetableDto;
import com.example.rafiq.planner.persistence.ClassAutomationStore;
import com.example.rafiq.planner.persistence.StudentPlannerStore;
import com.example.rafiq.planner.service.PlannerEngine.SeriesBundle;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class StudentPlannerService {
  private static final int MAX_CALENDAR_DAYS = 800;
  private static final Set<String> PLANNER_VIEWS =
      Set.of("week", "day", "month", "agenda", "deadlines");

  private final StudentPlannerStore store;
  private final ClassAutomationStore classStore;

  public StudentPlannerService(StudentPlannerStore store, ClassAutomationStore classStore) {
    this.store = store;
    this.classStore = classStore;
  }

  @Transactional
  public PlannerCalendarResponseDto calendar(
      AuthenticatedAccount actor,
      OffsetDateTime from,
      OffsetDateTime to,
      String rawTypes,
      UUID courseId) {
    UUID student = actor.getUserId();
    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    OffsetDateTime resolvedFrom =
        from != null ? from : now.toLocalDate().minusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC);
    OffsetDateTime resolvedTo = to != null ? to : resolvedFrom.plusDays(14);
    if (resolvedTo.isBefore(resolvedFrom)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End must be after start");
    }
    if (resolvedTo.isAfter(resolvedFrom.plusDays(MAX_CALENDAR_DAYS))) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Calendar window is too large");
    }

    List<TimetableDto> timetables = store.ensureAndListTimetables(student);
    PlannerSettingsDto settings = store.getSettings(student);
    Set<String> filterTypes = parseLowerSet(rawTypes);

    TimetableDto collegeTt =
        timetables.stream()
            .filter(t -> t.system() && "college".equals(t.kind()))
            .findFirst()
            .orElse(null);
    TimetableDto studyTt =
        timetables.stream().filter(t -> "study".equals(t.kind())).findFirst().orElse(null);

    List<PlannerEventDto> combined = new ArrayList<>();
    List<SeriesBundle> bundles = classStore.loadStudentSeriesBundles(student, courseId);
    combined.addAll(
        PlannerEngine.expandClassSeries(bundles, List.of(), collegeTt, resolvedFrom, resolvedTo, false));
    combined.addAll(
        store.loadDeadlineAndExamEvents(
            student, collegeTt, studyTt, resolvedFrom, resolvedTo, courseId, now));

    if (filterTypes != null && !filterTypes.isEmpty()) {
      combined =
          combined.stream()
              .filter(
                  e ->
                      filterTypes.contains(e.type().toLowerCase(Locale.ROOT))
                          || (e.sessionType() != null
                              && filterTypes.contains(e.sessionType().toLowerCase(Locale.ROOT))))
              .toList();
    }

    combined.sort(
        Comparator.comparing(
                PlannerEventDto::startsAt, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(PlannerEventDto::id));

    return new PlannerCalendarResponseDto(combined, List.of(), List.of(), timetables, settings);
  }

  @Transactional
  public DeadlinesBoardDto deadlines(AuthenticatedAccount actor, UUID courseId) {
    UUID student = actor.getUserId();
    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    List<TimetableDto> timetables = store.ensureAndListTimetables(student);
    TimetableDto collegeTt =
        timetables.stream()
            .filter(t -> t.system() && "college".equals(t.kind()))
            .findFirst()
            .orElse(null);
    TimetableDto studyTt =
        timetables.stream().filter(t -> "study".equals(t.kind())).findFirst().orElse(null);

    List<PlannerEventDto> all =
        store.loadDeadlineAndExamEvents(
            student, collegeTt, studyTt, now.minusDays(45), now.plusDays(120), courseId, now);

    ZoneId cairo = PlannerEngine.DEFAULT_ZONE;
    LocalDate todayCairo = now.atZoneSameInstant(cairo).toLocalDate();
    OffsetDateTime endOfToday =
        ZonedDateTime.of(todayCairo.plusDays(1), LocalTime.MIDNIGHT, cairo).toOffsetDateTime();
    OffsetDateTime endOfWeek = endOfToday.plusDays(7);

    List<PlannerEventDto> overdue = new ArrayList<>();
    List<PlannerEventDto> today = new ArrayList<>();
    List<PlannerEventDto> thisWeek = new ArrayList<>();
    List<PlannerEventDto> later = new ArrayList<>();

    for (PlannerEventDto ev : all) {
      if (!"assignment".equals(ev.type())
          && !"exam".equals(ev.type())
          && !"task".equals(ev.type())) {
        continue;
      }
      if ("submitted".equalsIgnoreCase(ev.status()) || "done".equalsIgnoreCase(ev.status())) {
        continue;
      }
      if (ev.startsAt() == null) continue;
      if (ev.startsAt().isBefore(now)) {
        overdue.add(ev);
      } else if (ev.startsAt().isBefore(endOfToday)) {
        today.add(ev);
      } else if (ev.startsAt().isBefore(endOfWeek)) {
        thisWeek.add(ev);
      } else {
        later.add(ev);
      }
    }
    return new DeadlinesBoardDto(overdue, today, thisWeek, later);
  }

  @Transactional(readOnly = true)
  public PlannerSettingsDto getSettings(AuthenticatedAccount actor) {
    return store.getSettings(actor.getUserId());
  }

  @Transactional
  public PlannerSettingsDto updateSettings(
      AuthenticatedAccount actor, SavePlannerSettingsRequest request) {
    PlannerSettingsDto cur = store.getSettings(actor.getUserId());
    if (request == null) return cur;
    short weekStart =
        request.weekStartDay() == null ? cur.weekStartDay() : request.weekStartDay();
    if (weekStart < 1 || weekStart > 7) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "weekStartDay must be 1..7");
    }
    short dayStart = request.dayStartHour() == null ? cur.dayStartHour() : request.dayStartHour();
    short dayEnd = request.dayEndHour() == null ? cur.dayEndHour() : request.dayEndHour();
    if (dayStart < 0 || dayStart > 22 || dayEnd <= dayStart || dayEnd > 24) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid dayStartHour / dayEndHour");
    }
    short buffer =
        request.travelBufferMin() == null ? cur.travelBufferMin() : request.travelBufferMin();
    String view =
        request.defaultView() == null
            ? cur.defaultView()
            : normalizeOption(request.defaultView(), PLANNER_VIEWS, "Invalid defaultView");
    return store.saveSettings(
        actor.getUserId(),
        new PlannerSettingsDto(
            weekStart,
            dayStart,
            dayEnd,
            buffer,
            view,
            cur.activeProfile(),
            cur.profilesJson()));
  }

  private static Set<String> parseLowerSet(String raw) {
    if (raw == null || raw.isBlank()) return null;
    Set<String> out = new LinkedHashSet<>();
    for (String part : raw.split(",")) {
      String v = part.strip().toLowerCase(Locale.ROOT);
      if (!v.isEmpty()) out.add(v);
    }
    return out.isEmpty() ? null : out;
  }

  private static String normalizeOption(String raw, Set<String> allowed, String message) {
    String v = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
    if (!allowed.contains(v)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    return v;
  }
}
