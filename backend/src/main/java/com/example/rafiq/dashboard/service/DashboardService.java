package com.example.rafiq.dashboard.service;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.classes.persistence.ClassWorkspaceQueries;
import com.example.rafiq.dashboard.api.DashboardDtos.Briefing;
import com.example.rafiq.dashboard.api.DashboardDtos.CalendarEvent;
import com.example.rafiq.dashboard.api.DashboardDtos.CourseHealth;
import com.example.rafiq.dashboard.api.DashboardDtos.CourseOptionDto;
import com.example.rafiq.dashboard.api.DashboardDtos.CreateStudySessionRequest;
import com.example.rafiq.dashboard.api.DashboardDtos.CreateTaskRequest;
import com.example.rafiq.dashboard.api.DashboardDtos.DailyStudy;
import com.example.rafiq.dashboard.api.DashboardDtos.DashboardOverview;
import com.example.rafiq.dashboard.api.DashboardDtos.Items;
import com.example.rafiq.dashboard.api.DashboardDtos.Recommendation;
import com.example.rafiq.dashboard.api.DashboardDtos.StudyGoal;
import com.example.rafiq.dashboard.api.DashboardDtos.StudyMetrics;
import com.example.rafiq.dashboard.api.DashboardDtos.StudySession;
import com.example.rafiq.dashboard.api.DashboardDtos.Task;
import com.example.rafiq.dashboard.api.DashboardDtos.UpdateStudySessionRequest;
import com.example.rafiq.dashboard.api.DashboardDtos.UpdateTaskRequest;
import com.example.rafiq.dashboard.api.DashboardDtos.WeeklySummary;
import com.example.rafiq.dashboard.persistence.DashboardQueries;
import com.example.rafiq.dashboard.persistence.DashboardQueries.CourseOption;
import com.example.rafiq.dashboard.persistence.DashboardQueries.CourseStats;
import com.example.rafiq.dashboard.persistence.DashboardQueries.StudyDay;
import com.example.rafiq.dashboard.persistence.PlannerStore;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DashboardService {
  private static final Set<String> EVENT_TYPES =
      Set.of("lecture", "assignment", "exam", "other", "task", "study");
  private static final Set<String> PRIORITIES = Set.of("low", "normal", "high");
  private static final Set<String> TASK_STATUSES = Set.of("todo", "in_progress", "done");
  private static final Set<String> SESSION_STATUSES =
      Set.of("planned", "completed", "cancelled");
  private static final int MAX_CALENDAR_RANGE_DAYS = 800;
  private static final ZoneOffset APP_OFFSET = ZoneOffset.UTC;

  private final DashboardQueries queries;
  private final PlannerStore planner;
  private final ClassWorkspaceQueries classQueries;

  public DashboardService(
      DashboardQueries queries, PlannerStore planner, ClassWorkspaceQueries classQueries) {
    this.queries = queries;
    this.planner = planner;
    this.classQueries = classQueries;
  }

  public DashboardOverview overview(AuthenticatedAccount account) {
    UUID student = account.getUserId();
    OffsetDateTime now = OffsetDateTime.now(APP_OFFSET);
    LocalDate today = now.toLocalDate();
    OffsetDateTime dayStart = today.atStartOfDay().atOffset(APP_OFFSET);
    OffsetDateTime dayEnd = today.plusDays(1).atStartOfDay().atOffset(APP_OFFSET);
    OffsetDateTime weekStart = today.minusDays(6).atStartOfDay().atOffset(APP_OFFSET);
    OffsetDateTime weekEnd = dayEnd;

    List<CourseHealth> courses = new ArrayList<>();
    for (CourseStats stats : queries.courseStats(student)) {
      DashboardInsights.Assessment assessment =
          DashboardInsights.assess(
              stats.lecturesTotal(),
              stats.lecturesOpened(),
              stats.assignmentsTotal(),
              stats.assignmentsDone(),
              stats.overdueAssignments(),
              stats.nextDeadlineAt(),
              now);
      courses.add(
          new CourseHealth(
              stats.id(),
              stats.name(),
              stats.code(),
              stats.status(),
              stats.lecturesTotal(),
              stats.lecturesOpened(),
              stats.assignmentsTotal(),
              stats.assignmentsDone(),
              assessment.progressPercent(),
              assessment.health(),
              account.getRoleCodes().contains("ADMIN") || stats.canManage(),
              stats.nextDeadlineAt(),
              stats.nextDeadlineTitle()));
    }

    long activityCount = queries.activityCountBetween(student, weekStart, weekEnd);
    WeeklySummary weekly =
        queries.weeklySummary(student, weekStart, weekEnd, activityCount);

    StudyMetrics study = studyMetrics(student, planner.goal(student), today, weekly.sessions());
    List<CalendarEvent> recentAndUpcoming =
        collectEvents(student, now.minusDays(30), now.plusDays(14), null, null);

    List<CalendarEvent> upcoming =
        recentAndUpcoming.stream()
            .filter(event -> event.startsAt() != null && !event.startsAt().isBefore(now))
            .filter(event -> !event.startsAt().isAfter(now.plusDays(7)))
            .limit(12)
            .toList();

    List<CalendarEvent> todayLectures =
        recentAndUpcoming.stream()
            .filter(event -> "lecture".equals(event.type()))
            .filter(event -> within(event.startsAt(), dayStart, dayEnd))
            .toList();
    List<CalendarEvent> dueToday =
        recentAndUpcoming.stream()
            .filter(event -> "assignment".equals(event.type()) || "task".equals(event.type()))
            .filter(event -> within(event.startsAt(), dayStart, dayEnd))
            .filter(event -> !isFinished(event.status()))
            .toList();
    List<CalendarEvent> upcomingDeadlines =
        recentAndUpcoming.stream()
            .filter(
                event ->
                    "assignment".equals(event.type())
                        || "exam".equals(event.type())
                        || "task".equals(event.type()))
            .filter(event -> event.startsAt() != null && !event.startsAt().isBefore(now))
            .filter(event -> !event.startsAt().isAfter(now.plusDays(7)))
            .filter(event -> !isFinished(event.status()))
            .toList();
    List<CalendarEvent> plannedSessions =
        recentAndUpcoming.stream()
            .filter(event -> "study".equals(event.type()))
            .filter(event -> event.startsAt() != null && !event.startsAt().isBefore(now))
            .filter(event -> !event.startsAt().isAfter(now.plusDays(7)))
            .toList();
    Briefing briefing =
        new Briefing(todayLectures, dueToday, upcomingDeadlines, plannedSessions);

    List<Recommendation> recommendations =
        DashboardInsights.recommend(courses, recentAndUpcoming, study, now);

    return new DashboardOverview(
        account.getUsername(),
        courses,
        queries.recentActivity(student),
        study,
        upcoming,
        weekly,
        briefing,
        recommendations);
  }

  public Items<CourseOptionDto> courseOptions(AuthenticatedAccount account) {
    boolean isAdmin = account.getRoleCodes().contains("ADMIN");
    List<CourseOptionDto> out = new ArrayList<>();
    for (CourseOption option : queries.courseOptions(account.getUserId())) {
      out.add(
          new CourseOptionDto(
              option.id(),
              option.name(),
              option.code(),
              option.status(),
              isAdmin || option.canManage()));
    }
    return new Items<>(out);
  }

  public Items<CalendarEvent> calendar(
      UUID student, OffsetDateTime from, OffsetDateTime to, String rawTypes, UUID courseId) {
    OffsetDateTime now = OffsetDateTime.now(APP_OFFSET);
    OffsetDateTime resolvedFrom =
        from != null ? from : now.toLocalDate().atStartOfDay().atOffset(APP_OFFSET);
    OffsetDateTime resolvedTo = to != null ? to : resolvedFrom.plusDays(30);
    if (resolvedTo.isBefore(resolvedFrom)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Calendar end must be after the start");
    }
    if (resolvedTo.isAfter(resolvedFrom.plusDays(MAX_CALENDAR_RANGE_DAYS))) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Calendar range is too large");
    }
    Set<String> types = parseEventTypes(rawTypes);
    return new Items<>(collectEvents(student, resolvedFrom, resolvedTo, courseId, types));
  }

  public Items<Task> tasks(UUID student, String rawStatus, UUID courseId) {
    String status = normalizeStatusFilter(rawStatus, TASK_STATUSES, "task status");
    return new Items<>(planner.tasks(student, status, courseId));
  }

  @Transactional
  public Task createTask(UUID student, CreateTaskRequest request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Task payload is required");
    }
    String title = normalizeRequired(request.title(), 200, "Enter a task title up to 200 characters");
    String notes = normalizeOptional(request.notes(), 4000, "Notes must be 4000 characters or fewer");
    String priority =
        request.priority() == null
            ? "normal"
            : normalizeOption(request.priority(), PRIORITIES, "Invalid task priority");
    Integer estimated = validateEstimatedMinutes(request.estimatedMinutes());
    requireEnrolledCourse(student, request.courseId());
    return planner.createTask(
        student, request.courseId(), title, notes, request.dueAt(), priority, estimated);
  }

  @Transactional
  public Task updateTask(UUID student, UUID taskId, UpdateTaskRequest request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Task payload is required");
    }
    Task existing =
        planner
            .findTask(student, taskId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));

    String title =
        request.title() == null
            ? existing.title()
            : normalizeRequired(request.title(), 200, "Enter a task title up to 200 characters");
    String notes;
    if (request.notes() == null) {
      notes = existing.notes();
    } else {
      notes = normalizeOptional(request.notes(), 4000, "Notes must be 4000 characters or fewer");
    }
    String priority =
        request.priority() == null
            ? existing.priority()
            : normalizeOption(request.priority(), PRIORITIES, "Invalid task priority");
    String status =
        request.status() == null
            ? existing.status()
            : normalizeOption(request.status(), TASK_STATUSES, "Invalid task status");
    Integer estimated =
        request.estimatedMinutes() == null
            ? existing.estimatedMinutes()
            : validateEstimatedMinutes(request.estimatedMinutes());
    UUID courseId = request.courseId() == null ? existing.courseId() : request.courseId();
    if (request.courseId() != null) requireEnrolledCourse(student, request.courseId());
    OffsetDateTime dueAt = request.dueAt() == null ? existing.dueAt() : request.dueAt();

    return planner
        .updateTask(
            student, taskId, courseId, title, notes, dueAt, priority, status, estimated)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));
  }

  @Transactional
  public void deleteTask(UUID student, UUID taskId) {
    if (!planner.deleteTask(student, taskId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found");
    }
  }

  public Items<StudySession> studySessions(
      UUID student, OffsetDateTime from, OffsetDateTime to, UUID courseId) {
    if (from != null && to != null && to.isBefore(from)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Session end must be after the start");
    }
    return new Items<>(planner.sessions(student, from, to, courseId));
  }

  @Transactional
  public StudySession createStudySession(
      UUID student, CreateStudySessionRequest request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Study session payload is required");
    }
    String title =
        normalizeRequired(request.title(), 200, "Enter a session title up to 200 characters");
    if (request.startsAt() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Session start time is required");
    }
    OffsetDateTime startsAt = request.startsAt();
    OffsetDateTime endsAt = request.endsAt();
    if (endsAt != null && endsAt.isBefore(startsAt)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Session end must be after the start");
    }
    int plannedMinutes;
    if (request.plannedMinutes() != null) {
      plannedMinutes = validatePlannedMinutes(request.plannedMinutes());
    } else if (endsAt != null) {
      long minutes = java.time.Duration.between(startsAt, endsAt).toMinutes();
      if (minutes < 1 || minutes > 1440) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Session length must be between 1 and 1440 minutes");
      }
      plannedMinutes = (int) minutes;
    } else {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Provide planned minutes or an end time");
    }
    requireEnrolledCourse(student, request.courseId());
    requireOwnedTask(student, request.taskId());
    return planner.createSession(
        student,
        request.courseId(),
        request.taskId(),
        title,
        startsAt,
        endsAt,
        plannedMinutes);
  }

  @Transactional
  public StudySession updateStudySession(
      UUID student, UUID sessionId, UpdateStudySessionRequest request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Study session payload is required");
    }
    StudySession existing =
        planner
            .findSession(student, sessionId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Study session not found"));

    String title =
        request.title() == null
            ? existing.title()
            : normalizeRequired(request.title(), 200, "Enter a session title up to 200 characters");
    OffsetDateTime startsAt = request.startsAt() == null ? existing.startsAt() : request.startsAt();
    OffsetDateTime endsAt = request.endsAt() == null ? existing.endsAt() : request.endsAt();
    if (endsAt != null && endsAt.isBefore(startsAt)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Session end must be after the start");
    }
    int plannedMinutes =
        request.plannedMinutes() == null
            ? existing.plannedMinutes()
            : validatePlannedMinutes(request.plannedMinutes());
    String status =
        request.status() == null
            ? existing.status()
            : normalizeOption(request.status(), SESSION_STATUSES, "Invalid study session status");
    Integer actualMinutes =
        request.actualMinutes() == null
            ? existing.actualMinutes()
            : validateActualMinutes(request.actualMinutes());
    if ("completed".equals(status) && actualMinutes == null) {
      actualMinutes = plannedMinutes;
    }
    UUID courseId = request.courseId() == null ? existing.courseId() : request.courseId();
    if (request.courseId() != null) requireEnrolledCourse(student, request.courseId());
    UUID taskId = request.taskId() == null ? existing.taskId() : request.taskId();
    if (request.taskId() != null) requireOwnedTask(student, request.taskId());

    return planner
        .updateSession(
            student,
            sessionId,
            courseId,
            taskId,
            title,
            startsAt,
            endsAt,
            plannedMinutes,
            actualMinutes,
            status)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Study session not found"));
  }

  @Transactional
  public void deleteStudySession(UUID student, UUID sessionId) {
    if (!planner.deleteSession(student, sessionId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Study session not found");
    }
  }

  public StudyGoal studyGoal(UUID student) {
    return new StudyGoal(planner.goal(student));
  }

  @Transactional
  public StudyGoal updateStudyGoal(UUID student, StudyGoal request) {
    if (request == null
        || request.weeklyMinutes() < 0
        || request.weeklyMinutes() > 10080) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Weekly goal must be between 0 and 10080 minutes");
    }
    planner.saveGoal(student, request.weeklyMinutes());
    return new StudyGoal(request.weeklyMinutes());
  }

  private StudyMetrics studyMetrics(
      UUID student, int weeklyGoal, LocalDate today, int sessionsThisWeek) {
    List<StudyDay> rows = queries.studyDays(student, today.minusDays(60).atStartOfDay().atOffset(APP_OFFSET));
    Map<LocalDate, Integer> byDay = new HashMap<>();
    for (StudyDay row : rows) {
      if (row.date() != null) byDay.merge(row.date(), row.minutes(), Integer::sum);
    }

    List<DailyStudy> daily = new ArrayList<>();
    int todayMinutes = 0;
    int weekMinutes = 0;
    int activeDays = 0;
    for (int offset = 6; offset >= 0; offset--) {
      LocalDate date = today.minusDays(offset);
      int minutes = byDay.getOrDefault(date, 0);
      daily.add(new DailyStudy(date, minutes));
      weekMinutes += minutes;
      if (minutes > 0) activeDays++;
      if (offset == 0) todayMinutes = minutes;
    }

    int streak = 0;
    LocalDate cursor = today;
    if (byDay.getOrDefault(cursor, 0) <= 0) {
      cursor = today.minusDays(1);
    }
    while (byDay.getOrDefault(cursor, 0) > 0 && streak < 366) {
      streak++;
      cursor = cursor.minusDays(1);
    }

    return new StudyMetrics(
        todayMinutes,
        weekMinutes,
        weeklyGoal,
        streak,
        activeDays,
        sessionsThisWeek,
        daily);
  }

  private List<CalendarEvent> collectEvents(
      UUID student,
      OffsetDateTime from,
      OffsetDateTime to,
      UUID courseId,
      Set<String> types) {
    OffsetDateTime now = OffsetDateTime.now(APP_OFFSET);
    List<CalendarEvent> events = new ArrayList<>();
    if (types == null || types.contains("lecture")) {
      events.addAll(
          CalendarExpander.expand(
              queries.lectureSlots(student, courseId), from, to));
    }
    if (types == null || types.contains("assignment")) {
      events.addAll(queries.assignmentEvents(student, from, to, courseId, now));
    }
    if (types == null || types.contains("exam") || types.contains("other")) {
      events.addAll(queries.courseEvents(student, from, to, courseId));
    }
    if (types == null || types.contains("task")) {
      events.addAll(queries.taskEvents(student, from, to, courseId));
    }
    if (types == null || types.contains("study")) {
      events.addAll(queries.sessionEvents(student, from, to, courseId));
    }
    List<CalendarEvent> sorted = CalendarExpander.dedupeAndSort(events);
    return types == null ? sorted : CalendarExpander.filterTypes(sorted, types);
  }

  private Set<String> parseEventTypes(String raw) {
    if (raw == null || raw.isBlank()) return null;
    Set<String> result = new LinkedHashSet<>();
    for (String part : raw.split(",")) {
      String value = part.strip().toLowerCase();
      if (value.isEmpty()) continue;
      if (!EVENT_TYPES.contains(value)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Unknown calendar event type: " + value);
      }
      result.add(value);
    }
    return result.isEmpty() ? null : result;
  }

  private void requireEnrolledCourse(UUID student, UUID courseId) {
    if (courseId == null) return;
    if (!classQueries.isEnrolled(student, courseId)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Choose one of your enrolled classes");
    }
  }

  private void requireOwnedTask(UUID student, UUID taskId) {
    if (taskId == null) return;
    if (planner.findTask(student, taskId).isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Choose one of your own tasks");
    }
  }

  private static String normalizeStatusFilter(String raw, Set<String> allowed, String label) {
    if (raw == null || raw.isBlank()) return null;
    return normalizeOption(raw, allowed, "Invalid " + label);
  }

  private static String normalizeOption(String raw, Set<String> allowed, String message) {
    String value = raw == null ? "" : raw.strip().toLowerCase();
    if (!allowed.contains(value)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    return value;
  }

  private static Integer validateEstimatedMinutes(Integer value) {
    if (value == null) return null;
    if (value < 1 || value > 1440) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Estimated minutes must be between 1 and 1440");
    }
    return value;
  }

  private static int validatePlannedMinutes(Integer value) {
    if (value == null || value < 1 || value > 1440) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Planned minutes must be between 1 and 1440");
    }
    return value;
  }

  private static Integer validateActualMinutes(Integer value) {
    if (value == null) return null;
    if (value < 0 || value > 1440) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Actual minutes must be between 0 and 1440");
    }
    return value;
  }

  private static String normalizeRequired(String raw, int maxCodePoints, String message) {
    String value = raw == null ? "" : raw.strip();
    if (value.isEmpty() || value.codePointCount(0, value.length()) > maxCodePoints) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    return value;
  }

  private static String normalizeOptional(String raw, int maxCodePoints, String message) {
    if (raw == null) return null;
    String value = raw.strip();
    if (value.isEmpty()) return null;
    if (value.codePointCount(0, value.length()) > maxCodePoints) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    return value;
  }

  private static boolean within(OffsetDateTime value, OffsetDateTime from, OffsetDateTime to) {
    return value != null && !value.isBefore(from) && value.isBefore(to);
  }

  private static boolean isFinished(String status) {
    return "submitted".equals(status) || "done".equals(status) || "cancelled".equals(status);
  }
}
