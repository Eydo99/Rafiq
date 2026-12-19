package com.example.rafiq.planner.service;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.classes.persistence.ClassWorkspaceQueries;
import com.example.rafiq.planner.api.PlannerDtos.DeadlinesBoardDto;
import com.example.rafiq.planner.api.PlannerDtos.Items;
import com.example.rafiq.planner.api.PlannerDtos.NoteBundleDto;
import com.example.rafiq.planner.api.PlannerDtos.PersonalEventDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerCalendarResponseDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerEventDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerNoteDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerSettingsDto;
import com.example.rafiq.planner.api.PlannerDtos.SavePlannerNoteRequest;
import com.example.rafiq.planner.api.PlannerDtos.SavePlannerSettingsRequest;
import com.example.rafiq.planner.api.PlannerDtos.SessionSeriesDto;
import com.example.rafiq.planner.api.PlannerDtos.TimetableDto;
import com.example.rafiq.planner.persistence.ClassAutomationStore;
import com.example.rafiq.planner.persistence.StudentPlannerStore;
import com.example.rafiq.planner.service.PlannerEngine.NoteFlags;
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
  private static final Set<String> NOTE_VISIBILITIES = Set.of("private", "class");
  private static final Set<String> NOTE_TARGETS =
      Set.of("series", "occurrence", "course_event", "assignment", "personal_event");
  private static final Set<String> PLANNER_VIEWS =
      Set.of("week", "day", "month", "agenda", "deadlines");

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

  public StudentPlannerService(
      StudentPlannerStore store,
      ClassAutomationStore classStore,
      ClassWorkspaceQueries classQueries) {
    this.store = store;
    this.classStore = classStore;
    this.classQueries = classQueries;
  }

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

    StudentPlannerStore.CalendarBootstrap bootstrap = store.loadCalendarBootstrap(student);
    List<TimetableDto> timetables = bootstrap.timetables();
    if (timetables.stream().noneMatch(t -> t.system() && "college".equals(t.kind()))) {
      timetables = store.ensureAndListTimetables(student);
    }
    PlannerSettingsDto settings = bootstrap.settings();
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

    Map<String, NoteFlags> noteFlags = store.loadBatchedNoteFlags(student);
    List<PlannerEventDto> decorated = decorateNoteFlags(combined, noteFlags);

    return new PlannerCalendarResponseDto(decorated, List.of(), List.of(), timetables, settings);
  }

  private static List<PlannerEventDto> decorateNoteFlags(
      List<PlannerEventDto> events, Map<String, NoteFlags> noteFlagsByKey) {
    if (noteFlagsByKey == null || noteFlagsByKey.isEmpty()) {
      return events;
    }
    List<PlannerEventDto> out = new ArrayList<>(events.size());
    for (PlannerEventDto ev : events) {
      NoteFlags occ = noteFlagsByKey.getOrDefault(ev.occurrenceKey(), NoteFlags.NONE);
      NoteFlags series =
          ev.seriesId() != null
              ? noteFlagsByKey.getOrDefault("series:" + ev.seriesId(), NoteFlags.NONE)
              : NoteFlags.NONE;
      boolean hasClass = ev.hasClassNote() || occ.hasClassNote() || series.hasClassNote();
      boolean hasMy = ev.hasMyNote() || occ.hasMyNote() || series.hasMyNote();
      int total = ev.noteCount() + occ.count() + series.count();
      out.add(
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
              hasClass,
              hasMy,
              total,
              ev.collisionGroupId(),
              ev.collisionSeverity(),
              ev.editable(),
              ev.flexibility(),
              ev.allowOverlap(),
              ev.collisionPriority()));
    }
    return out;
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
