package com.example.rafiq.planner.service;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.classes.persistence.ClassWorkspaceQueries;
import com.example.rafiq.dashboard.persistence.PlannerStore;
import com.example.rafiq.planner.api.PlannerDtos.AcademicTermDto;
import com.example.rafiq.planner.api.PlannerDtos.AcceptSuggestionItem;
import com.example.rafiq.planner.api.PlannerDtos.AcceptSuggestionsRequest;
import com.example.rafiq.planner.api.PlannerDtos.AttendanceOverrideDto;
import com.example.rafiq.planner.api.PlannerDtos.CollisionAckRequest;
import com.example.rafiq.planner.api.PlannerDtos.DeadlinesBoardDto;
import com.example.rafiq.planner.api.PlannerDtos.FreeSlotDto;
import com.example.rafiq.planner.api.PlannerDtos.Items;
import com.example.rafiq.planner.api.PlannerDtos.NoteBundleDto;
import com.example.rafiq.planner.api.PlannerDtos.PersonalEventDto;
import com.example.rafiq.planner.api.PlannerDtos.PersonalEventExceptionDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerCalendarResponseDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerEventDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerNoteDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerSettingsDto;
import com.example.rafiq.planner.api.PlannerDtos.SaveAttendanceOverrideRequest;
import com.example.rafiq.planner.api.PlannerDtos.SavePersonalEventExceptionRequest;
import com.example.rafiq.planner.api.PlannerDtos.SavePersonalEventRequest;
import com.example.rafiq.planner.api.PlannerDtos.SavePlannerNoteRequest;
import com.example.rafiq.planner.api.PlannerDtos.SavePlannerSettingsRequest;
import com.example.rafiq.planner.api.PlannerDtos.SaveTimetableRequest;
import com.example.rafiq.planner.api.PlannerDtos.SessionSeriesDto;
import com.example.rafiq.planner.api.PlannerDtos.SuggestionsResponseDto;
import com.example.rafiq.planner.api.PlannerDtos.TermBlackoutDto;
import com.example.rafiq.planner.api.PlannerDtos.TermWeekLoadDto;
import com.example.rafiq.planner.api.PlannerDtos.TimetableDto;
import com.example.rafiq.planner.api.PlannerDtos.UseSkippedTimeRequest;
import com.example.rafiq.planner.persistence.ClassAutomationStore;
import com.example.rafiq.planner.persistence.StudentPlannerStore;
import com.example.rafiq.planner.persistence.StudentPlannerStore.TimetableOwnerRow;
import com.example.rafiq.planner.service.PlannerEngine.CollisionPassResult;
import com.example.rafiq.planner.service.PlannerEngine.NoteFlags;
import com.example.rafiq.planner.service.PlannerEngine.SeriesBundle;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class StudentPlannerService {
  private static final int MAX_CALENDAR_DAYS = 800;
  private static final Set<String> TIMETABLE_KINDS =
      Set.of("study", "work", "personal", "custom");
  private static final Set<String> FLEXIBILITIES = Set.of("fixed", "flexible");
  private static final Set<String> PERSONAL_EX_ACTIONS = Set.of("cancel", "move");
  private static final Set<String> OVERRIDE_SCOPES = Set.of("occurrence", "following", "series");
  private static final Set<String> OVERRIDE_ACTIONS = Set.of("skip", "hide");
  private static final Set<String> NOTE_VISIBILITIES = Set.of("private", "class");
  private static final Set<String> NOTE_TARGETS =
      Set.of("series", "occurrence", "course_event", "assignment", "personal_event");
  private static final Set<String> PLANNER_VIEWS =
      Set.of("week", "day", "month", "agenda", "deadlines", "term");

  private static final Pattern SCRIPT_TAG =
      Pattern.compile("(?is)<(script|iframe|object|embed|style)[^>]*>.*?</\\1>");
  private static final Pattern SELF_DANGEROUS_TAG =
      Pattern.compile("(?is)<(script|iframe|object|embed|style)[^>]*/?>");
  private static final Pattern INLINE_EVENT_ATTR =
      Pattern.compile("(?i)\\son[a-z]+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)");
  private static final Pattern JS_PROTO =
      Pattern.compile("(?i)(href|src)\\s*=\\s*([\"']?)\\s*javascript:[^\"'\\s>]*\\2");
  private static final Pattern HTML_TAGS = Pattern.compile("<[^>]+>");

  private final StudentPlannerStore store;
  private final ClassAutomationStore classStore;
  private final ClassWorkspaceQueries classQueries;
  private final PlannerStore legacyPlannerStore;

  public StudentPlannerService(
      StudentPlannerStore store,
      ClassAutomationStore classStore,
      ClassWorkspaceQueries classQueries,
      PlannerStore legacyPlannerStore) {
    this.store = store;
    this.classStore = classStore;
    this.classQueries = classQueries;
    this.legacyPlannerStore = legacyPlannerStore;
  }

  // --- Unified Layered Calendar, Deadlines Board & Term Overview ---

  public PlannerCalendarResponseDto calendar(
      AuthenticatedAccount actor,
      OffsetDateTime from,
      OffsetDateTime to,
      String rawTimetables,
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

    StudentPlannerStore.CalendarBootstrap bootstrap = store.loadCalendarBootstrap(student);
    List<TimetableDto> timetables = bootstrap.timetables();
    if (timetables.stream().noneMatch(t -> t.system() && "college".equals(t.kind()))) {
      timetables = store.ensureAndListTimetables(student);
    }
    PlannerSettingsDto settings = bootstrap.settings();
    Set<UUID> filterTt = parseUuidSet(rawTimetables);
    Set<String> filterTypes = parseLowerSet(rawTypes);

    Map<UUID, TimetableDto> effectiveTimetables = new LinkedHashMap<>();
    TimetableDto collegeTt = null;
    TimetableDto studyTt = null;
    for (TimetableDto tt : timetables) {
      boolean visible = filterTt == null ? tt.visible() : filterTt.contains(tt.id());
      TimetableDto copy =
          new TimetableDto(
              tt.id(),
              tt.name(),
              tt.color(),
              tt.icon(),
              tt.kind(),
              tt.system(),
              visible,
              tt.collisionPriority(),
              tt.allowOverlap(),
              tt.defaultReminderMin(),
              tt.icsPath(),
              tt.sortOrder());
      effectiveTimetables.put(copy.id(), copy);
      if (copy.system() && "college".equals(copy.kind())) collegeTt = copy;
      if ("study".equals(copy.kind()) && studyTt == null) studyTt = copy;
    }

    List<PlannerEventDto> combined =
        assembleRawEvents(
            student,
            effectiveTimetables,
            collegeTt,
            studyTt,
            resolvedFrom,
            resolvedTo,
            courseId,
            now);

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

    List<FreeSlotDto> freeSlots =
        PlannerEngine.findFreeSlots(
            combined,
            resolvedFrom,
            resolvedTo,
            45,
            settings.dayStartHour(),
            settings.dayEndHour(),
            PlannerEngine.DEFAULT_ZONE);

    Set<String> acks = store.listCollisionAcks(student);
    Map<String, NoteFlags> noteFlags = store.loadBatchedNoteFlags(student);
    CollisionPassResult pass =
        PlannerEngine.runCollisionAndNotePass(
            combined, acks, noteFlags, settings.travelBufferMin(), freeSlots);

    return new PlannerCalendarResponseDto(
        pass.events(), pass.collisions(), freeSlots, timetables, settings);
  }

  @Transactional
  public DeadlinesBoardDto deadlines(AuthenticatedAccount actor, UUID courseId) {
    UUID student = actor.getUserId();
    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    List<TimetableDto> timetables = store.ensureAndListTimetables(student);
    TimetableDto collegeTt =
        timetables.stream().filter(t -> t.system() && "college".equals(t.kind())).findFirst().orElse(null);
    TimetableDto studyTt =
        timetables.stream().filter(t -> "study".equals(t.kind())).findFirst().orElse(null);
    // Always show deadlines regardless of temporary visibility toggle
    if (collegeTt != null && !collegeTt.visible()) {
      collegeTt =
          new TimetableDto(
              collegeTt.id(),
              collegeTt.name(),
              collegeTt.color(),
              collegeTt.icon(),
              collegeTt.kind(),
              true,
              true,
              collegeTt.collisionPriority(),
              collegeTt.allowOverlap(),
              collegeTt.defaultReminderMin(),
              collegeTt.icsPath(),
              collegeTt.sortOrder());
    }
    if (studyTt != null && !studyTt.visible()) {
      studyTt =
          new TimetableDto(
              studyTt.id(),
              studyTt.name(),
              studyTt.color(),
              studyTt.icon(),
              studyTt.kind(),
              false,
              true,
              studyTt.collisionPriority(),
              studyTt.allowOverlap(),
              studyTt.defaultReminderMin(),
              studyTt.icsPath(),
              studyTt.sortOrder());
    }

    List<PlannerEventDto> all =
        store.loadDeadlineAndExamEvents(
            student, collegeTt, studyTt, now.minusDays(45), now.plusDays(120), courseId, now);

    ZoneId cairo = PlannerEngine.DEFAULT_ZONE;
    LocalDate todayCairo = now.atZoneSameInstant(cairo).toLocalDate();
    OffsetDateTime endOfToday =
        ZonedDateTime.of(todayCairo.plusDays(1), java.time.LocalTime.MIDNIGHT, cairo)
            .toOffsetDateTime();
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

  @Transactional
  public Items<TermWeekLoadDto> termOverview(AuthenticatedAccount actor, UUID courseId) {
    UUID student = actor.getUserId();
    List<TimetableDto> timetables = store.ensureAndListTimetables(student);
    PlannerSettingsDto settings = store.getSettings(student);
    List<SeriesBundle> bundles = classStore.loadStudentSeriesBundles(student, courseId);

    AcademicTermDto activeTerm =
        bundles.stream()
            .map(SeriesBundle::term)
            .filter(java.util.Objects::nonNull)
            .findFirst()
            .orElse(null);

    LocalDate today = LocalDate.now(PlannerEngine.DEFAULT_ZONE);
    int weekStart =
        activeTerm != null ? activeTerm.weekStartDay() : settings.weekStartDay();
    LocalDate termStart =
        activeTerm != null
            ? activeTerm.startsOn()
            : PlannerEngine.startOfCustomWeek(today.minusWeeks(2), weekStart);
    LocalDate termEnd =
        activeTerm != null ? activeTerm.endsOn() : termStart.plusWeeks(14).minusDays(1);

    OffsetDateTime rangeFrom =
        ZonedDateTime.of(termStart, java.time.LocalTime.MIDNIGHT, PlannerEngine.DEFAULT_ZONE)
            .toOffsetDateTime();
    OffsetDateTime rangeTo =
        ZonedDateTime.of(
                termEnd.plusDays(1), java.time.LocalTime.MIDNIGHT, PlannerEngine.DEFAULT_ZONE)
            .toOffsetDateTime();

    Map<UUID, TimetableDto> ttMap = new LinkedHashMap<>();
    TimetableDto collegeTt = null;
    TimetableDto studyTt = null;
    for (TimetableDto tt : timetables) {
      ttMap.put(tt.id(), tt);
      if (tt.system() && "college".equals(tt.kind())) collegeTt = tt;
      if ("study".equals(tt.kind()) && studyTt == null) studyTt = tt;
    }

    List<PlannerEventDto> events =
        assembleRawEvents(
            student,
            ttMap,
            collegeTt,
            studyTt,
            rangeFrom,
            rangeTo,
            courseId,
            OffsetDateTime.now(ZoneOffset.UTC));

    List<TermWeekLoadDto> weeks = new ArrayList<>();
    LocalDate cursor = PlannerEngine.startOfCustomWeek(termStart, weekStart);
    int weekNum = 1;
    while (!cursor.isAfter(termEnd) && weekNum <= 24) {
      LocalDate weekEnd = cursor.plusDays(6);
      LocalDate wStart = cursor;
      LocalDate wEnd = weekEnd;

      int sessionsCount = 0;
      int deadlinesCount = 0;
      int examsCount = 0;
      for (PlannerEventDto ev : events) {
        if (ev.startsAt() == null || ev.skipped() || "cancelled".equalsIgnoreCase(ev.status())) {
          continue;
        }
        LocalDate d = ev.startsAt().atZoneSameInstant(PlannerEngine.DEFAULT_ZONE).toLocalDate();
        if (d.isBefore(wStart) || d.isAfter(wEnd)) continue;
        if ("exam".equals(ev.type())) {
          examsCount++;
        } else if ("assignment".equals(ev.type()) || "task".equals(ev.type())) {
          deadlinesCount++;
        } else if ("college".equals(ev.layer())) {
          sessionsCount++;
        }
      }

      List<String> holidayLabels = new ArrayList<>();
      if (activeTerm != null && activeTerm.blackouts() != null) {
        for (TermBlackoutDto b : activeTerm.blackouts()) {
          if (!b.toDate().isBefore(wStart) && !b.fromDate().isAfter(wEnd)) {
            holidayLabels.add(b.label());
          }
        }
      }

      int pressure = examsCount * 3 + deadlinesCount * 2 + (sessionsCount >= 12 ? 2 : 0);
      boolean crunch = examsCount >= 2 || (examsCount >= 1 && deadlinesCount >= 2) || deadlinesCount >= 4;
      String level = crunch || pressure >= 6 ? "high" : (pressure >= 3 ? "medium" : "normal");

      weeks.add(
          new TermWeekLoadDto(
              weekNum++,
              wStart,
              wEnd,
              sessionsCount,
              deadlinesCount,
              examsCount,
              holidayLabels,
              crunch,
              level));
      cursor = cursor.plusDays(7);
    }
    return new Items<>(weeks);
  }

  // --- Timetables CRUD ---

  @Transactional
  public Items<TimetableDto> listTimetables(AuthenticatedAccount actor) {
    return new Items<>(store.ensureAndListTimetables(actor.getUserId()));
  }

  @Transactional
  public TimetableDto createTimetable(AuthenticatedAccount actor, SaveTimetableRequest request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Timetable payload is required");
    }
    String name =
        normalizeRequired(request.name(), 100, "Enter a timetable name up to 100 characters");
    String color =
        request.color() == null || request.color().isBlank()
            ? "#2563eb"
            : normalizeRequired(request.color(), 24, "Invalid color");
    String icon =
        request.icon() == null || request.icon().isBlank()
            ? "calendar"
            : normalizeRequired(request.icon(), 40, "Invalid icon");
    String kind =
        request.kind() == null
            ? "custom"
            : normalizeOption(request.kind(), TIMETABLE_KINDS, "Invalid timetable kind");
    boolean visible = request.visible() == null || request.visible();
    short priority = validatePriority(request.collisionPriority(), (short) 50);
    boolean allowOverlap = Boolean.TRUE.equals(request.allowOverlap());
    Integer reminder = validateReminder(request.defaultReminderMin());
    short sortOrder = request.sortOrder() == null ? (short) 10 : request.sortOrder();

    store.ensureAndListTimetables(actor.getUserId());
    return store.createTimetable(
        actor.getUserId(),
        name,
        color,
        icon,
        kind,
        visible,
        priority,
        allowOverlap,
        reminder,
        sortOrder);
  }

  @Transactional
  public TimetableDto updateTimetable(
      AuthenticatedAccount actor, UUID timetableId, SaveTimetableRequest request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Timetable payload is required");
    }
    TimetableDto existing =
        store
            .findTimetable(actor.getUserId(), timetableId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable not found"));
    String name =
        request.name() == null || existing.system()
            ? existing.name()
            : normalizeRequired(request.name(), 100, "Enter a timetable name up to 100 characters");
    String color =
        request.color() == null
            ? existing.color()
            : normalizeRequired(request.color(), 24, "Invalid color");
    String icon =
        request.icon() == null
            ? existing.icon()
            : normalizeRequired(request.icon(), 40, "Invalid icon");
    boolean visible = request.visible() == null ? existing.visible() : request.visible();
    short priority =
        request.collisionPriority() == null
            ? existing.collisionPriority()
            : validatePriority(request.collisionPriority(), existing.collisionPriority());
    boolean allowOverlap =
        request.allowOverlap() == null ? existing.allowOverlap() : request.allowOverlap();
    Integer reminder =
        request.defaultReminderMin() == null
            ? existing.defaultReminderMin()
            : validateReminder(request.defaultReminderMin());
    short sortOrder = request.sortOrder() == null ? existing.sortOrder() : request.sortOrder();

    return store
        .updateTimetable(
            actor.getUserId(),
            timetableId,
            name,
            color,
            icon,
            visible,
            priority,
            allowOverlap,
            reminder,
            sortOrder)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable not found"));
  }

  @Transactional
  public void deleteTimetable(AuthenticatedAccount actor, UUID timetableId) {
    TimetableDto existing =
        store
            .findTimetable(actor.getUserId(), timetableId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable not found"));
    if (existing.system()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "The system College timetable cannot be deleted");
    }
    store.deleteTimetable(actor.getUserId(), timetableId);
  }

  // --- Personal Events & Recurrence Exceptions ---

  @Transactional(readOnly = true)
  public Items<PersonalEventDto> listPersonalEvents(
      AuthenticatedAccount actor, UUID optionalTimetableId) {
    return new Items<>(store.listPersonalEvents(actor.getUserId(), optionalTimetableId));
  }

  @Transactional
  public PersonalEventDto createPersonalEvent(
      AuthenticatedAccount actor, SavePersonalEventRequest request) {
    UUID userId = actor.getUserId();
    if (request == null || request.startsAt() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Event title and startsAt are required");
    }
    List<TimetableDto> timetables = store.ensureAndListTimetables(userId);
    TimetableDto tt = resolvePersonalTimetable(userId, timetables, request.timetableId());
    String title = normalizeRequired(request.title(), 200, "Enter an event title up to 200 characters");
    String notes = normalizeOptional(request.notes(), 4000, "Notes must be 4000 characters or fewer");
    String location =
        normalizeOptional(request.location(), 200, "Location must be 200 characters or fewer");
    OffsetDateTime startsAt = request.startsAt();
    OffsetDateTime endsAt =
        request.endsAt() != null ? request.endsAt() : startsAt.plusMinutes(60);
    if (endsAt.isBefore(startsAt)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "endsAt must be on or after startsAt");
    }
    String timezone =
        request.timezone() == null || request.timezone().isBlank()
            ? "Africa/Cairo"
            : PlannerEngine.safeZone(request.timezone()).getId();
    boolean allDay = Boolean.TRUE.equals(request.allDay());
    String rrule = normalizeOptional(request.rrule(), 400, "RRULE too long");
    String flexibility =
        request.flexibility() == null
            ? ("study".equals(tt.kind()) ? "flexible" : "fixed")
            : normalizeOption(request.flexibility(), FLEXIBILITIES, "Flexibility must be fixed or flexible");
    requireEnrolledIfPresent(userId, request.courseId());
    String color = normalizeOptional(request.color(), 24, "Color too long");
    Integer reminder = validateReminder(request.reminderMin());

    return store.createPersonalEvent(
        userId,
        tt.id(),
        title,
        notes,
        location,
        startsAt,
        endsAt,
        timezone,
        allDay,
        rrule,
        request.rruleUntil(),
        flexibility,
        request.courseId(),
        request.taskId(),
        color,
        reminder);
  }

  @Transactional
  public PersonalEventDto updatePersonalEvent(
      AuthenticatedAccount actor, UUID eventId, SavePersonalEventRequest request) {
    UUID userId = actor.getUserId();
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event payload is required");
    }
    PersonalEventDto existing =
        store
            .findPersonalEvent(userId, eventId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Personal event not found"));
    List<TimetableDto> timetables = store.ensureAndListTimetables(userId);
    TimetableDto tt =
        request.timetableId() == null
            ? store.findTimetable(userId, existing.timetableId()).orElseThrow()
            : resolvePersonalTimetable(userId, timetables, request.timetableId());
    String title =
        request.title() == null
            ? existing.title()
            : normalizeRequired(request.title(), 200, "Enter an event title up to 200 characters");
    String notes =
        request.notes() == null
            ? existing.notes()
            : normalizeOptional(request.notes(), 4000, "Notes too long");
    String location =
        request.location() == null
            ? existing.location()
            : normalizeOptional(request.location(), 200, "Location too long");
    OffsetDateTime startsAt = request.startsAt() == null ? existing.startsAt() : request.startsAt();
    OffsetDateTime endsAt = request.endsAt() == null ? existing.endsAt() : request.endsAt();
    if (endsAt.isBefore(startsAt)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "endsAt must be on or after startsAt");
    }
    String timezone =
        request.timezone() == null || request.timezone().isBlank()
            ? existing.timezone()
            : PlannerEngine.safeZone(request.timezone()).getId();
    boolean allDay = request.allDay() == null ? existing.allDay() : request.allDay();
    String rrule =
        request.rrule() == null
            ? existing.rrule()
            : normalizeOptional(request.rrule(), 400, "RRULE too long");
    LocalDate rruleUntil =
        request.rruleUntil() == null ? existing.rruleUntil() : request.rruleUntil();
    String flexibility =
        request.flexibility() == null
            ? existing.flexibility()
            : normalizeOption(request.flexibility(), FLEXIBILITIES, "Invalid flexibility");
    UUID courseId = request.courseId() == null ? existing.courseId() : request.courseId();
    requireEnrolledIfPresent(userId, courseId);
    UUID taskId = request.taskId() == null ? existing.taskId() : request.taskId();
    String color =
        request.color() == null
            ? existing.color()
            : normalizeOptional(request.color(), 24, "Color too long");
    Integer reminder =
        request.reminderMin() == null
            ? existing.reminderMin()
            : validateReminder(request.reminderMin());

    return store
        .updatePersonalEvent(
            userId,
            eventId,
            tt.id(),
            title,
            notes,
            location,
            startsAt,
            endsAt,
            timezone,
            allDay,
            rrule,
            rruleUntil,
            flexibility,
            courseId,
            taskId,
            color,
            reminder)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Personal event not found"));
  }

  @Transactional
  public void deletePersonalEvent(AuthenticatedAccount actor, UUID eventId) {
    if (!store.deletePersonalEvent(actor.getUserId(), eventId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Personal event not found");
    }
  }

  @Transactional
  public PersonalEventExceptionDto upsertPersonalEventException(
      AuthenticatedAccount actor,
      UUID eventId,
      SavePersonalEventExceptionRequest request) {
    store
        .findPersonalEvent(actor.getUserId(), eventId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Personal event not found"));
    if (request == null || request.originalDate() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "originalDate is required");
    }
    String action =
        normalizeOption(request.action(), PERSONAL_EX_ACTIONS, "Action must be cancel or move");
    return store.upsertPersonalEventException(
        eventId, request.originalDate(), action, request.newStartsAt(), request.newEndsAt());
  }

  // --- Strictly Private Skip / Hide Overrides & "Use This Time" ---

  public record ParsedSessionOccurrence(UUID seriesId, LocalDate originalDate) {}

  public static ParsedSessionOccurrence parseSessionOccurrenceKey(String key) {
    if (key == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Occurrence key is required");
    }
    String[] parts = key.strip().split(":");
    if (parts.length != 3 || !("session".equals(parts[0]) || "lecture".equals(parts[0]))) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Occurrence key must have format session:{seriesId}:{yyyy-MM-dd}");
    }
    try {
      return new ParsedSessionOccurrence(UUID.fromString(parts[1]), LocalDate.parse(parts[2]));
    } catch (RuntimeException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid occurrence key");
    }
  }

  @Transactional
  public AttendanceOverrideDto setOccurrenceOverride(
      AuthenticatedAccount actor,
      String occurrenceKey,
      SaveAttendanceOverrideRequest request) {
    ParsedSessionOccurrence parsed = parseSessionOccurrenceKey(occurrenceKey);
    SessionSeriesDto series =
        classStore
            .findSeries(null, parsed.seriesId())
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session series not found"));
    if (!classQueries.isEnrolled(actor.getUserId(), series.courseId())) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You can only override sessions of your enrolled courses");
    }
    String scope =
        request == null || request.scope() == null
            ? "occurrence"
            : normalizeOption(request.scope(), OVERRIDE_SCOPES, "Invalid override scope");
    String action =
        request == null || request.action() == null
            ? "skip"
            : normalizeOption(request.action(), OVERRIDE_ACTIONS, "Action must be skip or hide");
    String reason =
        request == null ? null : normalizeOptional(request.reason(), 200, "Reason too long");
    UUID replacementId = request != null ? request.replacementEventId() : null;
    if (replacementId != null
        && store.findPersonalEvent(actor.getUserId(), replacementId).isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid replacementEventId");
    }
    return store.saveOverride(
        actor.getUserId(),
        parsed.seriesId(),
        scope,
        "series".equals(scope) ? null : parsed.originalDate(),
        action,
        replacementId,
        reason);
  }

  @Transactional
  public void clearOccurrenceOverride(AuthenticatedAccount actor, String occurrenceKey) {
    ParsedSessionOccurrence parsed = parseSessionOccurrenceKey(occurrenceKey);
    store.clearOverrideForOccurrence(actor.getUserId(), parsed.seriesId(), parsed.originalDate());
  }

  @Transactional
  public PersonalEventDto useSkippedTime(
      AuthenticatedAccount actor, String occurrenceKey, UseSkippedTimeRequest request) {
    ParsedSessionOccurrence parsed = parseSessionOccurrenceKey(occurrenceKey);
    SessionSeriesDto series =
        classStore
            .findSeries(null, parsed.seriesId())
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session series not found"));
    if (!classQueries.isEnrolled(actor.getUserId(), series.courseId())) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You are not enrolled in this course");
    }
    ZoneId zone = PlannerEngine.safeZone(series.timezone());
    OffsetDateTime startsAt =
        ZonedDateTime.of(parsed.originalDate(), java.time.LocalTime.parse(series.startTime()), zone)
            .toOffsetDateTime();
    OffsetDateTime endsAt =
        ZonedDateTime.of(parsed.originalDate(), java.time.LocalTime.parse(series.endTime()), zone)
            .toOffsetDateTime();

    List<TimetableDto> timetables = store.ensureAndListTimetables(actor.getUserId());
    TimetableDto tt =
        resolvePersonalTimetable(
            actor.getUserId(), timetables, request != null ? request.timetableId() : null);
    String title =
        request != null && request.title() != null && !request.title().isBlank()
            ? normalizeRequired(request.title(), 200, "Title too long")
            : ("Study block (" + series.courseName() + ")");
    String flexibility =
        request != null && request.flexibility() != null
            ? normalizeOption(request.flexibility(), FLEXIBILITIES, "Invalid flexibility")
            : ("study".equals(tt.kind()) ? "flexible" : "fixed");
    String location =
        request != null ? normalizeOptional(request.location(), 200, "Location too long") : null;
    String notes =
        request != null ? normalizeOptional(request.notes(), 4000, "Notes too long") : null;

    PersonalEventDto created =
        store.createPersonalEvent(
            actor.getUserId(),
            tt.id(),
            title,
            notes,
            location,
            startsAt,
            endsAt,
            zone.getId(),
            false,
            null,
            null,
            flexibility,
            series.courseId(),
            null,
            null,
            tt.defaultReminderMin());

    store.saveOverride(
        actor.getUserId(),
        parsed.seriesId(),
        "occurrence",
        parsed.originalDate(),
        "skip",
        created.id(),
        "Used freed slot for " + title);
    return created;
  }

  // --- Rich-Text & Checklist Planner Notes ---

  @Transactional(readOnly = true)
  public NoteBundleDto noteBundle(
      AuthenticatedAccount actor,
      String rawTargetType,
      UUID targetId,
      LocalDate occurrenceDate,
      UUID optionalCourseId) {
    String targetType =
        normalizeOption(rawTargetType, NOTE_TARGETS, "Invalid note targetType");
    if (targetId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "targetId is required");
    }
    UUID courseId = resolveTargetCourseId(actor.getUserId(), targetType, targetId, optionalCourseId);
    boolean canManage =
        courseId != null
            && classQueries.canManageCourse(actor.getUserId(), actor.getRoleCodes(), courseId);
    if (courseId != null && !canManage && !classQueries.isEnrolled(actor.getUserId(), courseId)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You do not have access to this course's notes");
    }

    List<PlannerNoteDto> all =
        store.listNotesForTarget(actor.getUserId(), canManage, targetType, targetId, occurrenceDate);
    List<PlannerNoteDto> classNotes =
        all.stream().filter(n -> "class".equals(n.visibility())).toList();
    List<PlannerNoteDto> myNotes =
        all.stream().filter(n -> "private".equals(n.visibility())).toList();
    PlannerNoteDto lastTime =
        ("occurrence".equals(targetType) && occurrenceDate != null)
            ? store.findLastTimeSeriesNote(actor.getUserId(), targetId, occurrenceDate).orElse(null)
            : null;
    return new NoteBundleDto(classNotes, myNotes, lastTime);
  }

  @Transactional(readOnly = true)
  public Items<PlannerNoteDto> searchNotes(
      AuthenticatedAccount actor, UUID optionalCourseId, String query) {
    if (optionalCourseId != null
        && !classQueries.isEnrolled(actor.getUserId(), optionalCourseId)
        && !classQueries.canManageCourse(
            actor.getUserId(), actor.getRoleCodes(), optionalCourseId)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not enrolled in this course");
    }
    return new Items<>(store.searchNotes(actor.getUserId(), optionalCourseId, query));
  }

  @Transactional
  public PlannerNoteDto createNote(AuthenticatedAccount actor, SavePlannerNoteRequest request) {
    if (request == null || request.targetId() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Note targetId is required");
    }
    String targetType =
        normalizeOption(request.targetType(), NOTE_TARGETS, "Invalid note targetType");
    if ("occurrence".equals(targetType) && request.occurrenceDate() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "occurrenceDate is required for occurrence notes");
    }
    String visibility =
        request.visibility() == null
            ? "private"
            : normalizeOption(
                request.visibility(), NOTE_VISIBILITIES, "Visibility must be private or class");

    UUID courseId =
        resolveTargetCourseId(
            actor.getUserId(), targetType, request.targetId(), request.courseId());
    boolean canManage =
        courseId != null
            && classQueries.canManageCourse(actor.getUserId(), actor.getRoleCodes(), courseId);

    if ("class".equals(visibility)) {
      if (courseId == null || !canManage) {
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "Only class leaders can write public class notes");
      }
    } else if (courseId != null
        && !canManage
        && !classQueries.isEnrolled(actor.getUserId(), courseId)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You must be enrolled in the course to attach notes");
    }

    String title = normalizeOptional(request.title(), 200, "Note title must be <= 200 chars");
    String safeHtml = sanitizeRichHtml(request.contentHtml());
    String safeJson =
        request.contentJson() == null || request.contentJson().isBlank()
            ? "{}"
            : request.contentJson();
    if (safeJson.length() > 32000 || safeHtml.length() > 32000) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Note content is too large");
    }
    String plain =
        request.plainText() != null && !request.plainText().isBlank()
            ? request.plainText().strip()
            : stripTags(safeHtml);
    if (plain.isEmpty() && "{}".equals(safeJson) && title == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Note cannot be empty");
    }
    String color =
        request.color() == null || request.color().isBlank()
            ? "default"
            : normalizeRequired(request.color(), 24, "Invalid color");
    boolean pinned = Boolean.TRUE.equals(request.pinned());

    return store.createNote(
        actor.getUserId(),
        canManage,
        courseId,
        visibility,
        targetType,
        request.targetId(),
        request.occurrenceDate(),
        title,
        safeHtml,
        safeJson,
        plain,
        color,
        pinned);
  }

  @Transactional
  public PlannerNoteDto updateNote(
      AuthenticatedAccount actor, UUID noteId, SavePlannerNoteRequest request) {
    PlannerNoteDto existing =
        store
            .findNoteById(noteId, actor.getUserId(), false)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Note not found"));
    boolean canManage =
        existing.courseId() != null
            && classQueries.canManageCourse(
                actor.getUserId(), actor.getRoleCodes(), existing.courseId());
    if (!actor.getUserId().equals(existing.authorId())
        && !("class".equals(existing.visibility()) && canManage)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot edit another user's note");
    }

    String title =
        request.title() == null
            ? existing.title()
            : normalizeOptional(request.title(), 200, "Note title too long");
    String safeHtml =
        request.contentHtml() == null ? existing.contentHtml() : sanitizeRichHtml(request.contentHtml());
    String safeJson =
        request.contentJson() == null ? existing.contentJson() : request.contentJson();
    String plain =
        request.plainText() != null
            ? request.plainText().strip()
            : (request.contentHtml() != null ? stripTags(safeHtml) : existing.plainText());
    String color =
        request.color() == null
            ? existing.color()
            : normalizeRequired(request.color(), 24, "Invalid color");
    boolean pinned = request.pinned() == null ? existing.pinned() : request.pinned();

    return store
        .updateNote(noteId, actor.getUserId(), canManage, title, safeHtml, safeJson, plain, color, pinned)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Note not found"));
  }

  @Transactional
  public void deleteNote(AuthenticatedAccount actor, UUID noteId) {
    PlannerNoteDto existing =
        store
            .findNoteById(noteId, actor.getUserId(), false)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Note not found"));
    boolean canManage =
        existing.courseId() != null
            && classQueries.canManageCourse(
                actor.getUserId(), actor.getRoleCodes(), existing.courseId());
    if (!actor.getUserId().equals(existing.authorId())
        && !("class".equals(existing.visibility()) && canManage)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot delete another user's note");
    }
    store.deleteNote(noteId);
  }

  // --- Collisions, Free Time, Opt-In Suggestions, Settings & ICS ---

  @Transactional
  public void acknowledgeCollision(AuthenticatedAccount actor, CollisionAckRequest request) {
    if (request == null
        || request.keyA() == null
        || request.keyA().isBlank()
        || request.keyB() == null
        || request.keyB().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "keyA and keyB are required");
    }
    String[] ordered = PlannerEngine.canonicalOrderedPair(request.keyA(), request.keyB());
    store.upsertCollisionAck(actor.getUserId(), ordered[0], ordered[1]);
  }

  @Transactional
  public void unacknowledgeCollision(AuthenticatedAccount actor, CollisionAckRequest request) {
    if (request == null || request.keyA() == null || request.keyB() == null) return;
    String[] ordered = PlannerEngine.canonicalOrderedPair(request.keyA(), request.keyB());
    store.deleteCollisionAck(actor.getUserId(), ordered[0], ordered[1]);
  }

  @Transactional
  public Items<FreeSlotDto> freeTime(
      AuthenticatedAccount actor, OffsetDateTime from, OffsetDateTime to, Integer minMinutes) {
    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    OffsetDateTime resolvedFrom = from != null ? from : now;
    OffsetDateTime resolvedTo = to != null ? to : resolvedFrom.plusDays(7);
    int min = minMinutes != null ? Math.max(15, Math.min(720, minMinutes)) : 60;
    PlannerCalendarResponseDto cal =
        calendar(actor, resolvedFrom, resolvedTo, null, null, null);
    return new Items<>(
        PlannerEngine.findFreeSlots(
            cal.events(),
            resolvedFrom,
            resolvedTo,
            min,
            cal.settings().dayStartHour(),
            cal.settings().dayEndHour(),
            PlannerEngine.DEFAULT_ZONE));
  }

  @Transactional
  public SuggestionsResponseDto suggestions(
      AuthenticatedAccount actor, OffsetDateTime from, OffsetDateTime to) {
    UUID student = actor.getUserId();
    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    OffsetDateTime resolvedFrom = from != null ? from : now;
    OffsetDateTime resolvedTo = to != null ? to : resolvedFrom.plusDays(7);
    PlannerCalendarResponseDto cal =
        calendar(actor, resolvedFrom, resolvedTo.plusDays(7), null, null, null);
    List<FreeSlotDto> free =
        PlannerEngine.findFreeSlots(
            cal.events(),
            resolvedFrom,
            resolvedTo,
            45,
            cal.settings().dayStartHour(),
            cal.settings().dayEndHour(),
            PlannerEngine.DEFAULT_ZONE);
    int weeklyGoal = legacyPlannerStore.goal(student);
    int weekMinutes = store.studyMinutesInRange(student, now.minusDays(6), resolvedTo);
    return PlannerEngine.generateStudySuggestions(
        cal.events(), free, weeklyGoal, weekMinutes, now);
  }

  @Transactional
  public Items<PersonalEventDto> acceptSuggestions(
      AuthenticatedAccount actor, AcceptSuggestionsRequest request) {
    if (request == null || request.items() == null || request.items().isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No suggestions selected");
    }
    UUID student = actor.getUserId();
    List<TimetableDto> timetables = store.ensureAndListTimetables(student);
    TimetableDto defaultStudy =
        timetables.stream()
            .filter(t -> "study".equals(t.kind()) && !t.system())
            .findFirst()
            .orElseGet(
                () ->
                    timetables.stream()
                        .filter(t -> !t.system())
                        .findFirst()
                        .orElseThrow());

    List<PersonalEventDto> created = new ArrayList<>();
    for (AcceptSuggestionItem item : request.items()) {
      if (item == null || item.startsAt() == null || item.endsAt() == null) continue;
      TimetableDto tt =
          item.timetableId() != null
              ? resolvePersonalTimetable(student, timetables, item.timetableId())
              : defaultStudy;
      String title =
          normalizeRequired(item.title(), 200, "Suggested study block title is required");
      requireEnrolledIfPresent(student, item.courseId());
      created.add(
          store.createPersonalEvent(
              student,
              tt.id(),
              title,
              "Accepted smart study suggestion",
              null,
              item.startsAt(),
              item.endsAt(),
              "Africa/Cairo",
              false,
              null,
              null,
              "flexible",
              item.courseId(),
              item.taskId(),
              tt.color(),
              tt.defaultReminderMin()));
    }
    return new Items<>(created);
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
    if (buffer < 0 || buffer > 120) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "travelBufferMin must be 0..120");
    }
    String view =
        request.defaultView() == null
            ? cur.defaultView()
            : normalizeOption(request.defaultView(), PLANNER_VIEWS, "Invalid defaultView");
    String profile =
        request.activeProfile() == null
            ? cur.activeProfile()
            : normalizeRequired(request.activeProfile(), 40, "Invalid activeProfile");
    String profilesJson =
        request.profilesJson() == null ? cur.profilesJson() : request.profilesJson();

    return store.saveSettings(
        actor.getUserId(),
        new PlannerSettingsDto(
            weekStart, dayStart, dayEnd, buffer, view, profile, profilesJson));
  }

  @Transactional(readOnly = true)
  public String exportTimetableIcs(String rawToken) {
    String token = rawToken != null && rawToken.endsWith(".ics")
        ? rawToken.substring(0, rawToken.length() - 4)
        : rawToken;
    TimetableOwnerRow owner =
        store
            .findTimetableByIcsToken(token)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ICS feed not found"));
    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    OffsetDateTime from = now.minusDays(30);
    OffsetDateTime to = now.plusDays(150);

    TimetableDto tt = owner.timetable();
    List<PlannerEventDto> events;
    if (tt.system() && "college".equals(tt.kind())) {
      List<SeriesBundle> bundles = classStore.loadStudentSeriesBundles(owner.userId(), null);
      List<AttendanceOverrideDto> overrides = store.listOverrides(owner.userId());
      events = new ArrayList<>(
          PlannerEngine.expandClassSeries(bundles, overrides, tt, from, to, false));
      events.addAll(
          store.loadDeadlineAndExamEvents(owner.userId(), tt, null, from, to, null, now).stream()
              .filter(e -> "college".equals(e.layer()) || "deadline".equals(e.layer()))
              .toList());
    } else {
      List<PersonalEventDto> personal = store.listPersonalEvents(owner.userId(), tt.id());
      TimetableDto visibleCopy =
          new TimetableDto(
              tt.id(),
              tt.name(),
              tt.color(),
              tt.icon(),
              tt.kind(),
              false,
              true,
              tt.collisionPriority(),
              tt.allowOverlap(),
              tt.defaultReminderMin(),
              tt.icsPath(),
              tt.sortOrder());
      events =
          PlannerEngine.expandPersonalEvents(
              personal, Map.of(tt.id(), visibleCopy), from, to);
    }
    return PlannerEngine.toIcs("Rafiq · " + tt.name(), events);
  }

  // --- Private Helpers ---

  private List<PlannerEventDto> assembleRawEvents(
      UUID student,
      Map<UUID, TimetableDto> effectiveTimetables,
      TimetableDto collegeTt,
      TimetableDto studyTt,
      OffsetDateTime from,
      OffsetDateTime to,
      UUID courseId,
      OffsetDateTime now) {
    List<PlannerEventDto> combined = new ArrayList<>();

    // Layer 1 + 2 + 3: Leader session series + exceptions + student private overrides
    List<SeriesBundle> bundles = classStore.loadStudentSeriesBundles(student, courseId);
    List<AttendanceOverrideDto> overrides = store.listOverrides(student);
    combined.addAll(
        PlannerEngine.expandClassSeries(bundles, overrides, collegeTt, from, to, false));

    // Layer 4: Personal timetables (Study, Work, Gym, Custom) + RRULE + exceptions
    List<PersonalEventDto> personal = store.listPersonalEvents(student, null);
    if (courseId != null) {
      personal = personal.stream().filter(p -> courseId.equals(p.courseId())).toList();
    }
    combined.addAll(
        PlannerEngine.expandPersonalEvents(personal, effectiveTimetables, from, to));

    // Layer 5: Deadlines, exams, make-up sessions, tasks, and logged study sessions
    combined.addAll(
        store.loadDeadlineAndExamEvents(student, collegeTt, studyTt, from, to, courseId, now));

    return combined;
  }

  private TimetableDto resolvePersonalTimetable(
      UUID userId, List<TimetableDto> timetables, UUID requestedId) {
    if (requestedId != null) {
      TimetableDto found =
          store
              .findTimetable(userId, requestedId)
              .orElseThrow(
                  () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Timetable not found"));
      if (found.system()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "The College timetable is managed by class leaders; choose Study, Work, Personal, or a custom timetable");
      }
      return found;
    }
    return timetables.stream()
        .filter(t -> !t.system())
        .findFirst()
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "No personal timetable found"));
  }

  private UUID resolveTargetCourseId(
      UUID actorId, String targetType, UUID targetId, UUID fallbackCourseId) {
    if ("series".equals(targetType) || "occurrence".equals(targetType)) {
      return classStore
          .findSeries(null, targetId)
          .map(SessionSeriesDto::courseId)
          .orElse(fallbackCourseId);
    }
    if ("personal_event".equals(targetType)) {
      PersonalEventDto ev =
          store
              .findPersonalEvent(actorId, targetId)
              .orElseThrow(
                  () ->
                      new ResponseStatusException(
                          HttpStatus.NOT_FOUND, "Personal event not found"));
      return ev.courseId();
    }
    return fallbackCourseId;
  }

  private void requireEnrolledIfPresent(UUID student, UUID courseId) {
    if (courseId == null) return;
    if (!classQueries.isEnrolled(student, courseId)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Choose one of your enrolled courses");
    }
  }

  public static String sanitizeRichHtml(String raw) {
    if (raw == null || raw.isBlank()) return "";
    String cleaned = SCRIPT_TAG.matcher(raw).replaceAll("");
    cleaned = SELF_DANGEROUS_TAG.matcher(cleaned).replaceAll("");
    cleaned = INLINE_EVENT_ATTR.matcher(cleaned).replaceAll("");
    cleaned = JS_PROTO.matcher(cleaned).replaceAll("$1=$2#$2");
    return cleaned.strip();
  }

  private static String stripTags(String html) {
    if (html == null || html.isBlank()) return "";
    return HTML_TAGS.matcher(html).replaceAll(" ").replaceAll("\\s+", " ").strip();
  }

  private static short validatePriority(Short value, short fallback) {
    if (value == null) return fallback;
    if (value < 1 || value > 100) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "collisionPriority must be between 1 and 100");
    }
    return value;
  }

  private static Integer validateReminder(Integer value) {
    if (value == null) return null;
    if (value < 0 || value > 10080) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Reminder minutes must be between 0 and 10080");
    }
    return value;
  }

  private static Set<UUID> parseUuidSet(String raw) {
    if (raw == null || raw.isBlank()) return null;
    Set<UUID> out = new LinkedHashSet<>();
    for (String part : raw.split(",")) {
      if (part.isBlank()) continue;
      try {
        out.add(UUID.fromString(part.strip()));
      } catch (IllegalArgumentException ex) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid timetable UUID");
      }
    }
    return out;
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

  private static String normalizeRequired(String raw, int maxCodePoints, String message) {
    String v = raw == null ? "" : raw.strip();
    if (v.isEmpty() || v.codePointCount(0, v.length()) > maxCodePoints) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    return v;
  }

  private static String normalizeOptional(String raw, int maxCodePoints, String message) {
    if (raw == null) return null;
    String v = raw.strip();
    if (v.isEmpty()) return null;
    if (v.codePointCount(0, v.length()) > maxCodePoints) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    return v;
  }
}
