package com.example.rafiq.planner.service;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.classes.persistence.ClassWorkspaceQueries;
import com.example.rafiq.planner.api.PlannerDtos.AcademicClassDto;
import com.example.rafiq.planner.api.PlannerDtos.AcademicTermDto;
import com.example.rafiq.planner.api.PlannerDtos.AssignClassLeaderRequest;
import com.example.rafiq.planner.api.PlannerDtos.AttachCourseRequest;
import com.example.rafiq.planner.api.PlannerDtos.ClassConflictDto;
import com.example.rafiq.planner.api.PlannerDtos.ClassLeaderDto;
import com.example.rafiq.planner.api.PlannerDtos.CopyScheduleRequest;
import com.example.rafiq.planner.api.PlannerDtos.Items;
import com.example.rafiq.planner.api.PlannerDtos.PlannerEventDto;
import com.example.rafiq.planner.api.PlannerDtos.PublishScheduleRequest;
import com.example.rafiq.planner.api.PlannerDtos.PublishScheduleResult;
import com.example.rafiq.planner.api.PlannerDtos.SaveAcademicClassRequest;
import com.example.rafiq.planner.api.PlannerDtos.SaveAcademicTermRequest;
import com.example.rafiq.planner.api.PlannerDtos.SaveSessionExceptionRequest;
import com.example.rafiq.planner.api.PlannerDtos.SaveSessionSeriesRequest;
import com.example.rafiq.planner.api.PlannerDtos.SaveTermBlackoutRequest;
import com.example.rafiq.planner.api.PlannerDtos.ScheduleImportRequest;
import com.example.rafiq.planner.api.PlannerDtos.ScheduleImportResult;
import com.example.rafiq.planner.api.PlannerDtos.SessionExceptionDto;
import com.example.rafiq.planner.api.PlannerDtos.SessionSeriesDto;
import com.example.rafiq.planner.api.PlannerDtos.TermBlackoutDto;
import com.example.rafiq.planner.persistence.ClassAutomationStore;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ClassAutomationService {
  private static final Set<String> CLASS_STATUSES =
      Set.of("active", "upcoming", "completed", "archived");
  private static final Set<String> LEADER_ROLES = Set.of("LEADER", "CO_LEADER");
  private static final Set<String> BLACKOUT_KINDS =
      Set.of("holiday", "exam_period", "no_classes", "alt_timing");
  private static final Set<String> SESSION_TYPES =
      Set.of("lecture", "section", "lab", "tutorial", "seminar");
  private static final Set<String> WEEK_PATTERNS = Set.of("all", "odd", "even", "custom");
  private static final Set<String> SERIES_STATUSES = Set.of("draft", "published");
  private static final Set<String> EXCEPTION_ACTIONS = Set.of("cancel", "move", "modify");
  private static final String DEFAULT_TIMEZONE = "Africa/Cairo";

  private final ClassAutomationStore store;
  private final ClassWorkspaceQueries classQueries;

  public ClassAutomationService(ClassAutomationStore store, ClassWorkspaceQueries classQueries) {
    this.store = store;
    this.classQueries = classQueries;
  }

  // --- Academic Classes & Leaders ---

  @Transactional(readOnly = true)
  public Items<AcademicClassDto> listClasses(AuthenticatedAccount actor) {
    return new Items<>(
        store.listAcademicClassesForUser(actor.getUserId(), actor.getRoleCodes()));
  }

  @Transactional
  public AcademicClassDto createClass(
      AuthenticatedAccount actor, SaveAcademicClassRequest request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Class payload is required");
    }
    if (!actor.getRoleCodes().contains("ADMIN")
        && !classQueries.canManageAnyCourse(actor.getUserId(), actor.getRoleCodes())) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Only class leaders or admins can create an academic class");
    }
    String name = normalizeRequired(request.name(), 160, "Enter a class name up to 160 characters");
    String faculty = normalizeOptional(request.faculty(), 160, "Faculty must be 160 characters or fewer");
    String year =
        normalizeOptional(request.academicYear(), 30, "Academic year must be 30 characters or fewer");
    String joinCode =
        normalizeOptional(request.joinCode(), 32, "Join code must be 32 characters or fewer");
    String status =
        request.status() == null
            ? "active"
            : normalizeOption(request.status(), CLASS_STATUSES, "Invalid class status");
    return store.createAcademicClass(
        actor.getUserId(), actor.getRoleCodes(), name, faculty, year, joinCode, status);
  }

  @Transactional
  public Items<ClassLeaderDto> assignLeader(
      AuthenticatedAccount actor, UUID classId, AssignClassLeaderRequest request) {
    requireClassManager(actor, classId);
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Leader payload is required");
    }
    UUID targetUser = request.userId();
    if (targetUser == null && request.usernameOrEmail() != null) {
      targetUser =
          store
              .findUserIdByUsernameOrEmail(request.usernameOrEmail())
              .orElseThrow(
                  () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }
    if (targetUser == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Provide userId or usernameOrEmail");
    }
    String role =
        request.role() == null
            ? "CO_LEADER"
            : request.role().strip().toUpperCase(Locale.ROOT);
    if (!LEADER_ROLES.contains(role)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role must be LEADER or CO_LEADER");
    }
    store.upsertClassLeader(classId, targetUser, role);
    return new Items<>(store.listClassLeaders(classId));
  }

  @Transactional
  public AcademicClassDto attachCourse(
      AuthenticatedAccount actor, UUID classId, AttachCourseRequest request) {
    requireClassManager(actor, classId);
    if (request == null || request.courseId() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "courseId is required");
    }
    requireCourseManager(actor, request.courseId());
    if (!store.attachCourseToClass(classId, request.courseId())) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found");
    }
    return store
        .findAcademicClass(classId, actor.getUserId(), actor.getRoleCodes())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
  }

  // --- Terms & Blackouts ---

  @Transactional(readOnly = true)
  public Items<AcademicTermDto> listTerms(AuthenticatedAccount actor, UUID classId) {
    requireClassVisible(actor, classId);
    return new Items<>(store.listTerms(classId));
  }

  @Transactional
  public AcademicTermDto createTerm(
      AuthenticatedAccount actor, UUID classId, SaveAcademicTermRequest request) {
    requireClassManager(actor, classId);
    if (request == null || request.startsOn() == null || request.endsOn() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Term name, startsOn, and endsOn are required");
    }
    if (request.endsOn().isBefore(request.startsOn())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Term end date must be on or after start date");
    }
    String name = normalizeRequired(request.name(), 120, "Enter a term name up to 120 characters");
    short weekStartDay =
        request.weekStartDay() == null ? (short) 6 : validateDayOfWeek(request.weekStartDay());
    String timezone =
        request.timezone() == null || request.timezone().isBlank()
            ? DEFAULT_TIMEZONE
            : validateZone(request.timezone());
    boolean active = request.active() == null || request.active();
    return store.createTerm(
        classId, name, request.startsOn(), request.endsOn(), weekStartDay, timezone, active);
  }

  @Transactional
  public AcademicTermDto updateTerm(
      AuthenticatedAccount actor, UUID classId, UUID termId, SaveAcademicTermRequest request) {
    requireClassManager(actor, classId);
    AcademicTermDto existing =
        store
            .findTerm(termId)
            .filter(t -> classId.equals(t.classId()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Term not found"));
    String name =
        request.name() == null
            ? existing.name()
            : normalizeRequired(request.name(), 120, "Enter a term name up to 120 characters");
    LocalDate startsOn = request.startsOn() == null ? existing.startsOn() : request.startsOn();
    LocalDate endsOn = request.endsOn() == null ? existing.endsOn() : request.endsOn();
    if (endsOn.isBefore(startsOn)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Term end date must be on or after start date");
    }
    short weekStartDay =
        request.weekStartDay() == null
            ? existing.weekStartDay()
            : validateDayOfWeek(request.weekStartDay());
    String timezone =
        request.timezone() == null || request.timezone().isBlank()
            ? existing.timezone()
            : validateZone(request.timezone());
    boolean active = request.active() == null ? existing.active() : request.active();
    return store
        .updateTerm(classId, termId, name, startsOn, endsOn, weekStartDay, timezone, active)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Term not found"));
  }

  @Transactional
  public TermBlackoutDto createBlackout(
      AuthenticatedAccount actor, UUID classId, UUID termId, SaveTermBlackoutRequest request) {
    requireClassManager(actor, classId);
    store
        .findTerm(termId)
        .filter(t -> classId.equals(t.classId()))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Term not found"));
    if (request == null || request.fromDate() == null || request.toDate() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Blackout fromDate and toDate are required");
    }
    if (request.toDate().isBefore(request.fromDate())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Blackout toDate must be on or after fromDate");
    }
    String kind =
        normalizeOption(request.kind(), BLACKOUT_KINDS, "Invalid blackout kind");
    String label =
        normalizeRequired(request.label(), 160, "Enter a blackout label up to 160 characters");
    int shiftMinutes = request.shiftMinutes() == null ? 0 : request.shiftMinutes();
    if (shiftMinutes < -720 || shiftMinutes > 720) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "shiftMinutes must be between -720 and 720");
    }
    int scale = request.durationScalePct() == null ? 100 : request.durationScalePct();
    if (scale < 25 || scale > 200) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "durationScalePct must be between 25 and 200");
    }
    return store.createBlackout(
        termId,
        request.fromDate(),
        request.toDate(),
        kind,
        label,
        shiftMinutes,
        scale,
        request.timeShiftJson());
  }

  @Transactional
  public void deleteBlackout(
      AuthenticatedAccount actor, UUID classId, UUID termId, UUID blackoutId) {
    requireClassManager(actor, classId);
    store
        .findTerm(termId)
        .filter(t -> classId.equals(t.classId()))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Term not found"));
    if (!store.deleteBlackout(termId, blackoutId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Blackout not found");
    }
  }

  // --- Course Session Series & Exceptions ---

  @Transactional(readOnly = true)
  public Items<SessionSeriesDto> listCourseSessions(
      AuthenticatedAccount actor, UUID courseId) {
    boolean manager = requireCourseReader(actor, courseId);
    return new Items<>(store.listCourseSeries(courseId, manager));
  }

  @Transactional
  public SessionSeriesDto createSessionSeries(
      AuthenticatedAccount actor, UUID courseId, SaveSessionSeriesRequest request) {
    requireCourseManager(actor, courseId);
    SeriesValues v = normalizeSeries(request, null);
    return store.createSeries(
        courseId,
        actor.getUserId(),
        v.sessionType(),
        v.title(),
        v.instructor(),
        v.location(),
        v.room(),
        v.onlineUrl(),
        v.dayOfWeek(),
        v.startTime(),
        v.endTime(),
        v.timezone(),
        v.weekPattern(),
        v.customWeeks(),
        v.color(),
        v.status(),
        v.linkedResourceId(),
        v.validFrom(),
        v.validUntil());
  }

  @Transactional
  public SessionSeriesDto updateSessionSeries(
      AuthenticatedAccount actor,
      UUID courseId,
      UUID seriesId,
      SaveSessionSeriesRequest request) {
    requireCourseManager(actor, courseId);
    SessionSeriesDto existing =
        store
            .findSeries(courseId, seriesId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session series not found"));
    SeriesValues v = normalizeSeries(request, existing);
    LocalDate effectiveFrom = request != null ? request.effectiveFrom() : null;
    return store
        .updateSeriesVersioned(
            courseId,
            seriesId,
            existing.version(),
            v.sessionType(),
            v.title(),
            v.instructor(),
            v.location(),
            v.room(),
            v.onlineUrl(),
            v.dayOfWeek(),
            v.startTime(),
            v.endTime(),
            v.timezone(),
            v.weekPattern(),
            v.customWeeks(),
            v.color(),
            v.status(),
            v.linkedResourceId(),
            v.validFrom(),
            v.validUntil(),
            effectiveFrom)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session series not found"));
  }

  @Transactional
  public void deleteSessionSeries(AuthenticatedAccount actor, UUID courseId, UUID seriesId) {
    requireCourseManager(actor, courseId);
    if (!store.deleteSeries(courseId, seriesId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Session series not found");
    }
  }

  @Transactional
  public SessionExceptionDto upsertSessionException(
      AuthenticatedAccount actor,
      UUID courseId,
      UUID seriesId,
      SaveSessionExceptionRequest request) {
    requireCourseManager(actor, courseId);
    store
        .findSeries(courseId, seriesId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session series not found"));
    if (request == null || request.originalDate() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "originalDate is required");
    }
    String action =
        normalizeOption(
            request.action(), EXCEPTION_ACTIONS, "Exception action must be cancel, move, or modify");
    LocalTime newStart =
        request.newStartTime() == null || request.newStartTime().isBlank()
            ? null
            : parseTime(request.newStartTime(), "Invalid newStartTime");
    LocalTime newEnd =
        request.newEndTime() == null || request.newEndTime().isBlank()
            ? null
            : parseTime(request.newEndTime(), "Invalid newEndTime");
    if (newStart != null && newEnd != null && !newEnd.isAfter(newStart)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "newEndTime must be after newStartTime");
    }
    return store.upsertException(
        seriesId,
        actor.getUserId(),
        request.originalDate(),
        action,
        request.newDate(),
        newStart,
        newEnd,
        normalizeOptional(request.newLocation(), 200, "Location too long"),
        normalizeOptional(request.newRoom(), 100, "Room too long"),
        normalizeOptional(request.newOnlineUrl(), 2000, "Online link too long"),
        normalizeOptional(request.newInstructor(), 160, "Instructor too long"),
        normalizeOptional(request.reason(), 400, "Reason too long"));
  }

  @Transactional
  public void deleteSessionException(
      AuthenticatedAccount actor, UUID courseId, UUID seriesId, UUID exceptionId) {
    requireCourseManager(actor, courseId);
    store
        .findSeries(courseId, seriesId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session series not found"));
    if (!store.deleteException(seriesId, exceptionId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Exception not found");
    }
  }

  // --- Bulk Import (CSV / Pasted Grid), Copy, Preview, Publish & Conflicts ---

  @Transactional
  public ScheduleImportResult importSchedule(
      AuthenticatedAccount actor, UUID optionalClassId, ScheduleImportRequest request) {
    if (request == null || request.courseId() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "courseId and text are required");
    }
    if (optionalClassId != null) {
      requireClassManager(actor, optionalClassId);
    }
    requireCourseManager(actor, request.courseId());
    String raw = request.text() == null ? "" : request.text().strip();
    if (raw.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Paste CSV or table rows to import");
    }
    String timezone =
        request.timezone() == null || request.timezone().isBlank()
            ? DEFAULT_TIMEZONE
            : validateZone(request.timezone());
    LocalDate validFrom =
        request.validFrom() != null
            ? request.validFrom()
            : LocalDate.now(ZoneId.of(timezone));
    LocalDate validUntil = request.validUntil();

    List<SessionSeriesDto> drafts = new ArrayList<>();
    List<String> warnings = new ArrayList<>();
    String[] lines = raw.split("\\r?\\n");
    int lineNum = 0;

    for (String line : lines) {
      lineNum++;
      String trimmed = line.strip();
      if (trimmed.isEmpty()) continue;
      // Split by tab first (Excel/Word paste) or comma/semicolon (CSV)
      String[] cols =
          trimmed.contains("\t") ? trimmed.split("\\t") : trimmed.split("[,;]");
      if (cols.length < 4) {
        if (lineNum == 1) continue; // likely header
        warnings.add("Line " + lineNum + ": expected at least Type/Title, Day, Start, End");
        continue;
      }
      // Header detection
      String firstLower = cols[0].strip().toLowerCase(Locale.ROOT);
      if (lineNum == 1
          && (firstLower.equals("type")
              || firstLower.equals("title")
              || firstLower.equals("session_type"))) {
        continue;
      }

      try {
        // Format supported:
        // [sessionType,] title, day, startTime, endTime [, room/location, instructor, weekPattern]
        int offset = 0;
        String sessionType = "lecture";
        if (SESSION_TYPES.contains(firstLower)) {
          sessionType = firstLower;
          offset = 1;
        }
        if (cols.length < offset + 4) {
          warnings.add("Line " + lineNum + ": missing title, day, start, or end time");
          continue;
        }
        String title = normalizeRequired(cols[offset], 200, "Invalid title");
        short dayOfWeek = parseFlexibleDay(cols[offset + 1]);
        LocalTime startTime = parseTime(cols[offset + 2], "Missing start time");
        LocalTime endTime = parseTime(cols[offset + 3], "Missing end time");
        if (!endTime.isAfter(startTime)) {
          warnings.add("Line " + lineNum + ": end time must be after start time");
          continue;
        }
        String room =
            cols.length > offset + 4 ? normalizeOptional(cols[offset + 4], 100, "Room too long") : null;
        String instructor =
            cols.length > offset + 5
                ? normalizeOptional(cols[offset + 5], 160, "Instructor too long")
                : null;
        String weekPattern =
            cols.length > offset + 6 && WEEK_PATTERNS.contains(cols[offset + 6].strip().toLowerCase(Locale.ROOT))
                ? cols[offset + 6].strip().toLowerCase(Locale.ROOT)
                : "all";

        SessionSeriesDto created =
            store.createSeries(
                request.courseId(),
                actor.getUserId(),
                sessionType,
                title,
                instructor,
                room,
                room,
                null,
                dayOfWeek,
                startTime,
                endTime,
                timezone,
                weekPattern,
                null,
                null,
                "draft",
                null,
                validFrom,
                validUntil);
        drafts.add(created);
      } catch (RuntimeException ex) {
        warnings.add("Line " + lineNum + ": " + ex.getMessage());
      }
    }
    return new ScheduleImportResult(drafts.size(), drafts, warnings);
  }

  @Transactional
  public PublishScheduleResult publishClassSchedule(
      AuthenticatedAccount actor, UUID classId, PublishScheduleRequest request) {
    requireClassManager(actor, classId);
    UUID courseId = request != null ? request.courseId() : null;
    return new PublishScheduleResult(store.publishDraftsForClass(classId, courseId));
  }

  @Transactional
  public PublishScheduleResult publishCourseSchedule(
      AuthenticatedAccount actor, UUID courseId) {
    requireCourseManager(actor, courseId);
    return new PublishScheduleResult(store.publishDraftsForCourse(courseId));
  }

  @Transactional
  public Items<SessionSeriesDto> copyCourseSchedule(
      AuthenticatedAccount actor, CopyScheduleRequest request) {
    if (request == null || request.sourceCourseId() == null || request.targetCourseId() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "sourceCourseId and targetCourseId are required");
    }
    requireCourseReader(actor, request.sourceCourseId());
    requireCourseManager(actor, request.targetCourseId());
    List<SessionSeriesDto> source = store.listCourseSeries(request.sourceCourseId(), true);
    List<SessionSeriesDto> copied = new ArrayList<>(source.size());
    for (SessionSeriesDto s : source) {
      copied.add(
          store.createSeries(
              request.targetCourseId(),
              actor.getUserId(),
              s.sessionType(),
              s.title(),
              s.instructor(),
              s.location(),
              s.room(),
              s.onlineUrl(),
              s.dayOfWeek(),
              LocalTime.parse(s.startTime()),
              LocalTime.parse(s.endTime()),
              s.timezone(),
              s.weekPattern(),
              s.customWeeks(),
              s.color(),
              "draft",
              null,
              request.validFrom() != null ? request.validFrom() : s.validFrom(),
              null));
    }
    return new Items<>(copied);
  }

  @Transactional(readOnly = true)
  public Items<PlannerEventDto> previewClassSchedule(
      AuthenticatedAccount actor,
      UUID classId,
      UUID optionalCourseId,
      OffsetDateTime from,
      OffsetDateTime to) {
    requireClassManager(actor, classId);
    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    OffsetDateTime resolvedFrom = from != null ? from : now.minusDays(1);
    OffsetDateTime resolvedTo = to != null ? to : resolvedFrom.plusDays(14);
    List<PlannerEngine.SeriesBundle> bundles =
        store.loadClassPreviewBundles(classId, optionalCourseId);
    return new Items<>(
        PlannerEngine.expandClassSeries(bundles, List.of(), null, resolvedFrom, resolvedTo, true));
  }

  @Transactional(readOnly = true)
  public Items<ClassConflictDto> classConflicts(AuthenticatedAccount actor, UUID classId) {
    requireClassManager(actor, classId);
    return new Items<>(
        PlannerEngine.detectLeaderClassConflicts(store.listClassSeries(classId, true)));
  }

  @Transactional(readOnly = true)
  public Items<ClassConflictDto> courseConflicts(AuthenticatedAccount actor, UUID courseId) {
    requireCourseManager(actor, courseId);
    return new Items<>(
        PlannerEngine.detectLeaderClassConflicts(store.listCourseSeries(courseId, true)));
  }

  // --- Validation & Auth Helpers ---

  private void requireClassManager(AuthenticatedAccount actor, UUID classId) {
    if (classId == null
        || store.findAcademicClass(classId, actor.getUserId(), actor.getRoleCodes()).isEmpty()) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic class not found");
    }
    if (!store.canManageAcademicClass(actor.getUserId(), actor.getRoleCodes(), classId)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Only class leaders can manage this academic class");
    }
  }

  private void requireClassVisible(AuthenticatedAccount actor, UUID classId) {
    AcademicClassDto found =
        store
            .findAcademicClass(classId, actor.getUserId(), actor.getRoleCodes())
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic class not found"));
    boolean enrolledInAny =
        found.courses().stream()
            .anyMatch(c -> classQueries.isEnrolled(actor.getUserId(), c.id()));
    if (!found.canManage() && !enrolledInAny) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You do not belong to this academic class");
    }
  }

  private void requireCourseManager(AuthenticatedAccount actor, UUID courseId) {
    if (courseId == null || classQueries.findCourseTarget(courseId).isEmpty()) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found");
    }
    if (!classQueries.canManageCourse(actor.getUserId(), actor.getRoleCodes(), courseId)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Only class leaders or course admins can manage sessions");
    }
  }

  private boolean requireCourseReader(AuthenticatedAccount actor, UUID courseId) {
    if (courseId == null || classQueries.findCourseTarget(courseId).isEmpty()) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found");
    }
    boolean manager =
        classQueries.canManageCourse(actor.getUserId(), actor.getRoleCodes(), courseId);
    if (!manager && !classQueries.isEnrolled(actor.getUserId(), courseId)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You are not enrolled in this course");
    }
    return manager;
  }

  private record SeriesValues(
      String sessionType,
      String title,
      String instructor,
      String location,
      String room,
      String onlineUrl,
      int dayOfWeek,
      LocalTime startTime,
      LocalTime endTime,
      String timezone,
      String weekPattern,
      String customWeeks,
      String color,
      String status,
      UUID linkedResourceId,
      LocalDate validFrom,
      LocalDate validUntil) {}

  private SeriesValues normalizeSeries(
      SaveSessionSeriesRequest req, SessionSeriesDto existing) {
    if (req == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Session series payload is required");
    }
    String sessionType =
        req.sessionType() == null
            ? (existing != null ? existing.sessionType() : "lecture")
            : normalizeOption(req.sessionType(), SESSION_TYPES, "Invalid sessionType");
    String title =
        req.title() == null && existing != null
            ? existing.title()
            : normalizeRequired(req.title(), 200, "Enter a session title up to 200 characters");
    String instructor =
        req.instructor() == null && existing != null
            ? existing.instructor()
            : normalizeOptional(req.instructor(), 160, "Instructor must be 160 characters or fewer");
    String location =
        req.location() == null && existing != null
            ? existing.location()
            : normalizeOptional(req.location(), 200, "Location must be 200 characters or fewer");
    String room =
        req.room() == null && existing != null
            ? existing.room()
            : normalizeOptional(req.room(), 100, "Room must be 100 characters or fewer");
    String onlineUrl =
        req.onlineUrl() == null && existing != null
            ? existing.onlineUrl()
            : normalizeOptional(req.onlineUrl(), 2000, "Online link must be 2000 characters or fewer");
    if (existing == null && req.dayOfWeek() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dayOfWeek is required");
    }
    int dayOfWeek =
        req.dayOfWeek() == null ? existing.dayOfWeek() : validateDayOfWeek(req.dayOfWeek());
    LocalTime startTime =
        req.startTime() == null && existing != null
            ? LocalTime.parse(existing.startTime())
            : parseTime(req.startTime(), "Start time is required");
    LocalTime endTime =
        req.endTime() == null && existing != null
            ? LocalTime.parse(existing.endTime())
            : parseTime(req.endTime(), "End time is required");
    if (!endTime.isAfter(startTime)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Session end time must be after start time");
    }
    String timezone =
        req.timezone() == null || req.timezone().isBlank()
            ? (existing != null ? existing.timezone() : DEFAULT_TIMEZONE)
            : validateZone(req.timezone());
    String weekPattern =
        req.weekPattern() == null
            ? (existing != null ? existing.weekPattern() : "all")
            : normalizeOption(req.weekPattern(), WEEK_PATTERNS, "Invalid weekPattern");
    String customWeeks =
        req.customWeeks() == null && existing != null
            ? existing.customWeeks()
            : normalizeOptional(req.customWeeks(), 200, "customWeeks too long");
    String color =
        req.color() == null && existing != null
            ? existing.color()
            : normalizeOptional(req.color(), 24, "Color too long");
    String status =
        req.status() == null
            ? (existing != null ? existing.status() : "published")
            : normalizeOption(req.status(), SERIES_STATUSES, "Status must be draft or published");
    UUID linkedResourceId =
        req.linkedResourceId() == null && existing != null
            ? existing.linkedResourceId()
            : req.linkedResourceId();
    LocalDate validFrom =
        req.validFrom() != null
            ? req.validFrom()
            : (existing != null ? existing.validFrom() : LocalDate.now(ZoneId.of(timezone)));
    LocalDate validUntil =
        req.validUntil() != null
            ? req.validUntil()
            : (existing != null ? existing.validUntil() : null);
    if (validUntil != null && validUntil.isBefore(validFrom)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "validUntil must be on or after validFrom");
    }
    return new SeriesValues(
        sessionType,
        title,
        instructor,
        location,
        room,
        onlineUrl,
        dayOfWeek,
        startTime,
        endTime,
        timezone,
        weekPattern,
        customWeeks,
        color,
        status,
        linkedResourceId,
        validFrom,
        validUntil);
  }

  private static short validateDayOfWeek(short value) {
    if (value < 1 || value > 7) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "dayOfWeek must be between 1 (Monday) and 7 (Sunday)");
    }
    return value;
  }

  private static short parseFlexibleDay(String raw) {
    String v = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
    try {
      int n = Integer.parseInt(v);
      return validateDayOfWeek((short) n);
    } catch (NumberFormatException ignored) {
    }
    if (v.startsWith("mon") || v.equals("الاثنين") || v.equals("الإثنين")) return 1;
    if (v.startsWith("tue") || v.equals("الثلاثاء")) return 2;
    if (v.startsWith("wed") || v.equals("الأربعاء") || v.equals("الاربعاء")) return 3;
    if (v.startsWith("thu") || v.equals("الخميس")) return 4;
    if (v.startsWith("fri") || v.equals("الجمعة")) return 5;
    if (v.startsWith("sat") || v.equals("السبت")) return 6;
    if (v.startsWith("sun") || v.equals("الأحد") || v.equals("الاحد")) return 7;
    throw new IllegalArgumentException("Unrecognized day: " + raw);
  }

  private static LocalTime parseTime(String raw, String missingMessage) {
    if (raw == null || raw.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, missingMessage);
    }
    try {
      return LocalTime.parse(raw.strip());
    } catch (DateTimeParseException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Time must use HH:mm format");
    }
  }

  private static String validateZone(String raw) {
    String v = raw.strip();
    try {
      ZoneId.of(v);
      return v;
    } catch (RuntimeException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid IANA timezone");
    }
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
