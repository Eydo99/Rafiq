package com.example.rafiq.planner.persistence;

import com.example.rafiq.planner.api.PlannerDtos.AttendanceOverrideDto;
import com.example.rafiq.planner.api.PlannerDtos.PersonalEventDto;
import com.example.rafiq.planner.api.PlannerDtos.PersonalEventExceptionDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerEventDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerNoteDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerSettingsDto;
import com.example.rafiq.planner.api.PlannerDtos.TimetableDto;
import com.example.rafiq.planner.service.PlannerEngine.NoteFlags;
import java.security.SecureRandom;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class StudentPlannerStore {
  private static final SecureRandom RANDOM = new SecureRandom();

  private final JdbcClient jdbc;

  public StudentPlannerStore(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public record TimetableOwnerRow(UUID userId, TimetableDto timetable) {}

  // --- Timetables ---

  @Transactional
  public record CalendarBootstrap(
      List<TimetableDto> timetables, PlannerSettingsDto settings) {}

  public CalendarBootstrap loadCalendarBootstrap(UUID userId) {
    record Row(TimetableDto timetable, PlannerSettingsDto settings) {}
    List<Row> rows =
        jdbc.sql(
                """
                select t.id, t.name, t.color, t.icon, t.kind, t.is_system, t.visible,
                       t.collision_priority, t.allow_overlap, t.default_reminder_min,
                       t.ics_token, t.sort_order,
                       s.week_start_day, s.day_start_hour, s.day_end_hour,
                       s.travel_buffer_min, s.default_view, s.active_profile, s.profiles_json
                from (select * from timetable where user_id = :userId) t
                full outer join (
                    select * from user_planner_settings where user_id = :userId
                ) s on true
                order by t.is_system desc nulls last, t.sort_order asc nulls last,
                         t.created_at asc nulls last, t.id nulls last
                """)
            .param("userId", userId)
            .query(
                (rs, row) -> {
                  TimetableDto timetable =
                      rs.getObject("id", UUID.class) != null ? mapTimetable(rs) : null;
                  PlannerSettingsDto settings =
                      rs.getObject("week_start_day") != null
                          ? new PlannerSettingsDto(
                              rs.getShort("week_start_day"),
                              rs.getShort("day_start_hour"),
                              rs.getShort("day_end_hour"),
                              rs.getShort("travel_buffer_min"),
                              rs.getString("default_view"),
                              rs.getString("active_profile"),
                              rs.getString("profiles_json"))
                          : null;
                  return new Row(timetable, settings);
                })
            .list();
    List<TimetableDto> timetables = new ArrayList<>();
    PlannerSettingsDto settings = null;
    for (Row row : rows) {
      if (row.timetable() != null) timetables.add(row.timetable());
      if (settings == null && row.settings() != null) settings = row.settings();
    }
    if (settings == null) {
      settings =
          new PlannerSettingsDto(
              (short) 6, (short) 8, (short) 22, (short) 15, "week", "full_week", "[]");
    }
    return new CalendarBootstrap(timetables, settings);
  }

  public List<TimetableDto> ensureAndListTimetables(UUID userId) {
    List<TimetableDto> existing = listTimetablesRaw(userId);
    boolean hasCollege = existing.stream().anyMatch(t -> t.system() && "college".equals(t.kind()));
    if (!hasCollege) {
      createTimetableInternal(
          userId, "College", "#0f766e", "graduation-cap", "college", true, true, (short) 100, false, 15, (short) 0);
      if (existing.isEmpty()) {
        createTimetableInternal(
            userId, "Study", "#1d4ed8", "book-open", "study", false, true, (short) 50, false, 10, (short) 1);
        createTimetableInternal(
            userId, "Work", "#b45309", "briefcase", "work", false, true, (short) 80, false, 15, (short) 2);
        createTimetableInternal(
            userId, "Personal", "#6d28d9", "sparkles", "personal", false, true, (short) 30, false, null, (short) 3);
      }
      return listTimetablesRaw(userId);
    }
    return existing;
  }

  private List<TimetableDto> listTimetablesRaw(UUID userId) {
    return jdbc.sql(
            """
            select id, name, color, icon, kind, is_system, visible, collision_priority,
                   allow_overlap, default_reminder_min, ics_token, sort_order
            from timetable
            where user_id = :userId
            order by is_system desc, sort_order asc, created_at asc, id
            """)
        .param("userId", userId)
        .query((rs, row) -> mapTimetable(rs))
        .list();
  }

  public Optional<TimetableDto> findTimetable(UUID userId, UUID timetableId) {
    return jdbc.sql(
            """
            select id, name, color, icon, kind, is_system, visible, collision_priority,
                   allow_overlap, default_reminder_min, ics_token, sort_order
            from timetable
            where id = :id and user_id = :userId
            """)
        .param("id", timetableId)
        .param("userId", userId)
        .query((rs, row) -> mapTimetable(rs))
        .optional();
  }

  public Optional<TimetableOwnerRow> findTimetableByIcsToken(String token) {
    if (token == null || token.isBlank()) return Optional.empty();
    return jdbc.sql(
            """
            select user_id, id, name, color, icon, kind, is_system, visible, collision_priority,
                   allow_overlap, default_reminder_min, ics_token, sort_order
            from timetable
            where ics_token = :token
            """)
        .param("token", token.strip())
        .query(
            (rs, row) ->
                new TimetableOwnerRow(
                    rs.getObject("user_id", UUID.class), mapTimetable(rs)))
        .optional();
  }

  public TimetableDto createTimetable(
      UUID userId,
      String name,
      String color,
      String icon,
      String kind,
      boolean visible,
      short collisionPriority,
      boolean allowOverlap,
      Integer defaultReminderMin,
      short sortOrder) {
    return createTimetableInternal(
        userId,
        name,
        color,
        icon,
        kind,
        false,
        visible,
        collisionPriority,
        allowOverlap,
        defaultReminderMin,
        sortOrder);
  }

  private TimetableDto createTimetableInternal(
      UUID userId,
      String name,
      String color,
      String icon,
      String kind,
      boolean isSystem,
      boolean visible,
      short collisionPriority,
      boolean allowOverlap,
      Integer defaultReminderMin,
      short sortOrder) {
    UUID id = UUID.randomUUID();
    String token = generateIcsToken();
    jdbc.sql(
            """
            insert into timetable
              (id, user_id, name, color, icon, kind, is_system, visible, collision_priority,
               allow_overlap, default_reminder_min, ics_token, sort_order)
            values
              (:id, :userId, :name, :color, :icon, :kind, :isSystem, :visible, :priority,
               :allowOverlap, cast(:reminder as integer), :token, :sortOrder)
            on conflict do nothing
            """)
        .param("id", id)
        .param("userId", userId)
        .param("name", name)
        .param("color", color)
        .param("icon", icon)
        .param("kind", kind)
        .param("isSystem", isSystem)
        .param("visible", visible)
        .param("priority", collisionPriority)
        .param("allowOverlap", allowOverlap)
        .param("reminder", defaultReminderMin)
        .param("token", token)
        .param("sortOrder", sortOrder)
        .update();
    return findTimetable(userId, id)
        .orElseGet(() -> listTimetablesRaw(userId).get(0));
  }

  public Optional<TimetableDto> updateTimetable(
      UUID userId,
      UUID timetableId,
      String name,
      String color,
      String icon,
      boolean visible,
      short collisionPriority,
      boolean allowOverlap,
      Integer defaultReminderMin,
      short sortOrder) {
    int updated =
        jdbc.sql(
                """
                update timetable
                set name = :name,
                    color = :color,
                    icon = :icon,
                    visible = :visible,
                    collision_priority = :priority,
                    allow_overlap = :allowOverlap,
                    default_reminder_min = cast(:reminder as integer),
                    sort_order = :sortOrder,
                    updated_at = clock_timestamp()
                where id = :id and user_id = :userId
                """)
            .param("name", name)
            .param("color", color)
            .param("icon", icon)
            .param("visible", visible)
            .param("priority", collisionPriority)
            .param("allowOverlap", allowOverlap)
            .param("reminder", defaultReminderMin)
            .param("sortOrder", sortOrder)
            .param("id", timetableId)
            .param("userId", userId)
            .update();
    return updated > 0 ? findTimetable(userId, timetableId) : Optional.empty();
  }

  public boolean deleteTimetable(UUID userId, UUID timetableId) {
    return jdbc.sql(
                "delete from timetable where id = :id and user_id = :userId and not is_system")
            .param("id", timetableId)
            .param("userId", userId)
            .update()
        > 0;
  }

  // --- Personal Events & Exceptions ---

  public List<PersonalEventDto> listPersonalEvents(UUID userId, UUID optionalTimetableId) {
    List<PersonalEventDto> items =
        jdbc.sql(
                """
                select e.id, e.timetable_id, t.name as timetable_name, e.title, e.notes, e.location,
                       e.starts_at, e.ends_at, e.timezone, e.all_day, e.rrule, e.rrule_until,
                       e.flexibility, e.course_id, e.task_id, e.color, e.reminder_min
                from personal_event e
                join timetable t on t.id = e.timetable_id
                where e.user_id = :userId
                  and (cast(:timetableId as uuid) is null or e.timetable_id = :timetableId)
                order by e.starts_at asc, e.id
                """)
            .param("userId", userId)
            .param("timetableId", optionalTimetableId)
            .query((rs, row) -> mapPersonalEvent(rs, List.of()))
            .list();
    if (items.isEmpty()) return items;
    Map<UUID, List<PersonalEventExceptionDto>> exceptionsByEvent =
        loadPersonalEventExceptionsByEvent(
            items.stream().map(PersonalEventDto::id).distinct().toList());
    List<PersonalEventDto> hydrated = new ArrayList<>(items.size());
    for (PersonalEventDto item : items) {
      hydrated.add(
          new PersonalEventDto(
              item.id(),
              item.timetableId(),
              item.timetableName(),
              item.title(),
              item.notes(),
              item.location(),
              item.startsAt(),
              item.endsAt(),
              item.timezone(),
              item.allDay(),
              item.rrule(),
              item.rruleUntil(),
              item.flexibility(),
              item.courseId(),
              item.taskId(),
              item.color(),
              item.reminderMin(),
              exceptionsByEvent.getOrDefault(item.id(), List.of())));
    }
    return hydrated;
  }

  public Optional<PersonalEventDto> findPersonalEvent(UUID userId, UUID eventId) {
    return jdbc.sql(
            """
            select e.id, e.timetable_id, t.name as timetable_name, e.title, e.notes, e.location,
                   e.starts_at, e.ends_at, e.timezone, e.all_day, e.rrule, e.rrule_until,
                   e.flexibility, e.course_id, e.task_id, e.color, e.reminder_min
            from personal_event e
            join timetable t on t.id = e.timetable_id
            where e.id = :eventId and e.user_id = :userId
            """)
        .param("eventId", eventId)
        .param("userId", userId)
        .query((rs, row) -> mapPersonalEvent(rs, listPersonalEventExceptions(eventId)))
        .optional();
  }

  public PersonalEventDto createPersonalEvent(
      UUID userId,
      UUID timetableId,
      String title,
      String notes,
      String location,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      String timezone,
      boolean allDay,
      String rrule,
      LocalDate rruleUntil,
      String flexibility,
      UUID courseId,
      UUID taskId,
      String color,
      Integer reminderMin) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into personal_event
              (id, user_id, timetable_id, title, notes, location, starts_at, ends_at,
               timezone, all_day, rrule, rrule_until, flexibility, course_id, task_id,
               color, reminder_min)
            values
              (:id, :userId, :timetableId, :title, cast(:notes as text), cast(:location as text),
               :startsAt, :endsAt, :timezone, :allDay, cast(:rrule as text),
               cast(:rruleUntil as date), :flexibility, cast(:courseId as uuid),
               cast(:taskId as uuid), cast(:color as text), cast(:reminderMin as integer))
            """)
        .param("id", id)
        .param("userId", userId)
        .param("timetableId", timetableId)
        .param("title", title)
        .param("notes", notes)
        .param("location", location)
        .param("startsAt", startsAt)
        .param("endsAt", endsAt)
        .param("timezone", timezone)
        .param("allDay", allDay)
        .param("rrule", rrule)
        .param("rruleUntil", rruleUntil)
        .param("flexibility", flexibility)
        .param("courseId", courseId)
        .param("taskId", taskId)
        .param("color", color)
        .param("reminderMin", reminderMin)
        .update();
    return findPersonalEvent(userId, id).orElseThrow();
  }

  public Optional<PersonalEventDto> updatePersonalEvent(
      UUID userId,
      UUID eventId,
      UUID timetableId,
      String title,
      String notes,
      String location,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      String timezone,
      boolean allDay,
      String rrule,
      LocalDate rruleUntil,
      String flexibility,
      UUID courseId,
      UUID taskId,
      String color,
      Integer reminderMin) {
    int updated =
        jdbc.sql(
                """
                update personal_event
                set timetable_id = :timetableId,
                    title = :title,
                    notes = cast(:notes as text),
                    location = cast(:location as text),
                    starts_at = :startsAt,
                    ends_at = :endsAt,
                    timezone = :timezone,
                    all_day = :allDay,
                    rrule = cast(:rrule as text),
                    rrule_until = cast(:rruleUntil as date),
                    flexibility = :flexibility,
                    course_id = cast(:courseId as uuid),
                    task_id = cast(:taskId as uuid),
                    color = cast(:color as text),
                    reminder_min = cast(:reminderMin as integer),
                    updated_at = clock_timestamp()
                where id = :eventId and user_id = :userId
                """)
            .param("timetableId", timetableId)
            .param("title", title)
            .param("notes", notes)
            .param("location", location)
            .param("startsAt", startsAt)
            .param("endsAt", endsAt)
            .param("timezone", timezone)
            .param("allDay", allDay)
            .param("rrule", rrule)
            .param("rruleUntil", rruleUntil)
            .param("flexibility", flexibility)
            .param("courseId", courseId)
            .param("taskId", taskId)
            .param("color", color)
            .param("reminderMin", reminderMin)
            .param("eventId", eventId)
            .param("userId", userId)
            .update();
    return updated > 0 ? findPersonalEvent(userId, eventId) : Optional.empty();
  }

  public boolean deletePersonalEvent(UUID userId, UUID eventId) {
    return jdbc.sql("delete from personal_event where id = :eventId and user_id = :userId")
            .param("eventId", eventId)
            .param("userId", userId)
            .update()
        > 0;
  }

  private Map<UUID, List<PersonalEventExceptionDto>> loadPersonalEventExceptionsByEvent(
      Collection<UUID> eventIds) {
    if (eventIds.isEmpty()) return Map.of();
    Map<UUID, List<PersonalEventExceptionDto>> out = new HashMap<>();
    jdbc.sql(
            """
            select id, event_id, original_date, action, new_starts_at, new_ends_at
            from personal_event_exception
            where event_id in (:eventIds)
            order by event_id, original_date, id
            """)
        .param("eventIds", eventIds)
        .query(
            (rs, row) -> {
              PersonalEventExceptionDto exception =
                  new PersonalEventExceptionDto(
                      rs.getObject("id", UUID.class),
                      rs.getObject("event_id", UUID.class),
                      rs.getObject("original_date", LocalDate.class),
                      rs.getString("action"),
                      rs.getObject("new_starts_at", OffsetDateTime.class),
                      rs.getObject("new_ends_at", OffsetDateTime.class));
              out.computeIfAbsent(exception.eventId(), key -> new ArrayList<>()).add(exception);
              return exception;
            })
        .list();
    return out;
  }

  public List<PersonalEventExceptionDto> listPersonalEventExceptions(UUID eventId) {
    return jdbc.sql(
            """
            select id, event_id, original_date, action, new_starts_at, new_ends_at
            from personal_event_exception
            where event_id = :eventId
            order by original_date, id
            """)
        .param("eventId", eventId)
        .query(
            (rs, row) ->
                new PersonalEventExceptionDto(
                    rs.getObject("id", UUID.class),
                    rs.getObject("event_id", UUID.class),
                    rs.getObject("original_date", LocalDate.class),
                    rs.getString("action"),
                    rs.getObject("new_starts_at", OffsetDateTime.class),
                    rs.getObject("new_ends_at", OffsetDateTime.class)))
        .list();
  }

  public PersonalEventExceptionDto upsertPersonalEventException(
      UUID eventId,
      LocalDate originalDate,
      String action,
      OffsetDateTime newStartsAt,
      OffsetDateTime newEndsAt) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into personal_event_exception
              (id, event_id, original_date, action, new_starts_at, new_ends_at)
            values
              (:id, :eventId, :originalDate, :action,
               cast(:newStartsAt as timestamptz), cast(:newEndsAt as timestamptz))
            on conflict (event_id, original_date) do update
              set action = excluded.action,
                  new_starts_at = excluded.new_starts_at,
                  new_ends_at = excluded.new_ends_at
            """)
        .param("id", id)
        .param("eventId", eventId)
        .param("originalDate", originalDate)
        .param("action", action)
        .param("newStartsAt", newStartsAt)
        .param("newEndsAt", newEndsAt)
        .update();
    return jdbc.sql(
            """
            select id, event_id, original_date, action, new_starts_at, new_ends_at
            from personal_event_exception
            where event_id = :eventId and original_date = :originalDate
            """)
        .param("eventId", eventId)
        .param("originalDate", originalDate)
        .query(
            (rs, row) ->
                new PersonalEventExceptionDto(
                    rs.getObject("id", UUID.class),
                    rs.getObject("event_id", UUID.class),
                    rs.getObject("original_date", LocalDate.class),
                    rs.getString("action"),
                    rs.getObject("new_starts_at", OffsetDateTime.class),
                    rs.getObject("new_ends_at", OffsetDateTime.class)))
        .single();
  }

  // --- Strictly Private Attendance Overrides (Skip / Hide) ---

  public List<AttendanceOverrideDto> listOverrides(UUID userId) {
    return jdbc.sql(
            """
            select id, series_id, scope, occurrence_date, action, replacement_event_id, reason, created_at
            from attendance_override
            where user_id = :userId
            order by created_at desc, id
            """)
        .param("userId", userId)
        .query((rs, row) -> mapOverride(rs))
        .list();
  }

  public AttendanceOverrideDto saveOverride(
      UUID userId,
      UUID seriesId,
      String scope,
      LocalDate occurrenceDate,
      String action,
      UUID replacementEventId,
      String reason) {
    // Clean any overlapping override of identical scope + date for this user & series
    if ("series".equals(scope)) {
      jdbc.sql("delete from attendance_override where user_id = :userId and series_id = :seriesId")
          .param("userId", userId)
          .param("seriesId", seriesId)
          .update();
    } else {
      jdbc.sql(
              """
              delete from attendance_override
              where user_id = :userId
                and series_id = :seriesId
                and scope = :scope
                and occurrence_date = :occurrenceDate
              """)
          .param("userId", userId)
          .param("seriesId", seriesId)
          .param("scope", scope)
          .param("occurrenceDate", occurrenceDate)
          .update();
    }
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into attendance_override
              (id, user_id, series_id, scope, occurrence_date, action, replacement_event_id, reason, created_at, updated_at)
            values
              (:id, :userId, :seriesId, :scope, cast(:occurrenceDate as date),
               :action, cast(:replacementEventId as uuid), cast(:reason as text),
               clock_timestamp(), clock_timestamp())
            """)
        .param("id", id)
        .param("userId", userId)
        .param("seriesId", seriesId)
        .param("scope", scope)
        .param("occurrenceDate", "series".equals(scope) ? null : occurrenceDate)
        .param("action", action)
        .param("replacementEventId", replacementEventId)
        .param("reason", reason)
        .update();
    return jdbc.sql(
            """
            select id, series_id, scope, occurrence_date, action, replacement_event_id, reason, created_at
            from attendance_override where id = :id and user_id = :userId
            """)
        .param("id", id)
        .param("userId", userId)
        .query((rs, row) -> mapOverride(rs))
        .single();
  }

  public boolean clearOverrideForOccurrence(
      UUID userId, UUID seriesId, LocalDate occurrenceDate) {
    int deleted =
        jdbc.sql(
                """
                delete from attendance_override
                where user_id = :userId
                  and series_id = :seriesId
                  and (
                    (scope = 'occurrence' and occurrence_date = :occurrenceDate)
                    or (scope = 'following' and occurrence_date <= :occurrenceDate)
                    or scope = 'series'
                  )
                """)
            .param("userId", userId)
            .param("seriesId", seriesId)
            .param("occurrenceDate", occurrenceDate)
            .update();
    return deleted > 0;
  }

  // --- Rich-Text & Checklist Planner Notes ---

  public List<PlannerNoteDto> listNotesForTarget(
      UUID viewerId,
      boolean canManageCourse,
      String targetType,
      UUID targetId,
      LocalDate occurrenceDate) {
    return jdbc.sql(
            """
            select n.id, n.author_id, u.username as author_name, n.course_id, n.visibility,
                   n.target_type, n.target_id, n.occurrence_date, n.title, n.content_html,
                   n.content_json, n.plain_text, n.color, n.pinned, n.updated_at
            from planner_note n
            join app_user u on u.id = n.author_id
            where (
                (n.target_type = :targetType and n.target_id = :targetId
                  and (cast(:occurrenceDate as date) is null or n.occurrence_date = :occurrenceDate))
                or (:includeSeries and n.target_type = 'series' and n.target_id = :targetId)
            )
            and (
                (n.visibility = 'private' and n.author_id = :viewerId)
                or n.visibility = 'class'
            )
            order by n.pinned desc, n.updated_at desc, n.id
            """)
        .param("targetType", targetType)
        .param("targetId", targetId)
        .param("occurrenceDate", occurrenceDate)
        .param("includeSeries", "occurrence".equals(targetType))
        .param("viewerId", viewerId)
        .query((rs, row) -> mapNote(rs, viewerId, canManageCourse))
        .list();
  }

  public Optional<PlannerNoteDto> findLastTimeSeriesNote(
      UUID viewerId, UUID seriesId, LocalDate beforeDate) {
    if (seriesId == null || beforeDate == null) return Optional.empty();
    return jdbc.sql(
            """
            select n.id, n.author_id, u.username as author_name, n.course_id, n.visibility,
                   n.target_type, n.target_id, n.occurrence_date, n.title, n.content_html,
                   n.content_json, n.plain_text, n.color, n.pinned, n.updated_at
            from planner_note n
            join app_user u on u.id = n.author_id
            where n.target_type = 'occurrence'
              and n.target_id = :seriesId
              and n.occurrence_date < :beforeDate
              and ((n.visibility = 'private' and n.author_id = :viewerId) or n.visibility = 'class')
            order by (n.author_id = :viewerId) desc, n.occurrence_date desc, n.updated_at desc
            limit 1
            """)
        .param("seriesId", seriesId)
        .param("beforeDate", beforeDate)
        .param("viewerId", viewerId)
        .query((rs, row) -> mapNote(rs, viewerId, false))
        .optional();
  }

  public List<PlannerNoteDto> searchNotes(
      UUID viewerId, UUID optionalCourseId, String query) {
    String likePattern =
        query == null || query.isBlank() ? null : "%" + query.strip().toLowerCase() + "%";
    return jdbc.sql(
            """
            select n.id, n.author_id, u.username as author_name, n.course_id, n.visibility,
                   n.target_type, n.target_id, n.occurrence_date, n.title, n.content_html,
                   n.content_json, n.plain_text, n.color, n.pinned, n.updated_at
            from planner_note n
            join app_user u on u.id = n.author_id
            left join student_course sc on sc.course_id = n.course_id and sc.user_id = :viewerId
            where (
                (n.visibility = 'private' and n.author_id = :viewerId)
                or (n.visibility = 'class' and sc.user_id is not null)
            )
            and (cast(:courseId as uuid) is null or n.course_id = :courseId)
            and (
                cast(:pattern as text) is null
                or lower(coalesce(n.title, '')) like :pattern
                or lower(n.plain_text) like :pattern
            )
            order by n.pinned desc, n.updated_at desc, n.id
            limit 60
            """)
        .param("viewerId", viewerId)
        .param("courseId", optionalCourseId)
        .param("pattern", likePattern)
        .query((rs, row) -> mapNote(rs, viewerId, false))
        .list();
  }

  public Optional<PlannerNoteDto> findNoteById(UUID noteId, UUID viewerId, boolean canManage) {
    return jdbc.sql(
            """
            select n.id, n.author_id, u.username as author_name, n.course_id, n.visibility,
                   n.target_type, n.target_id, n.occurrence_date, n.title, n.content_html,
                   n.content_json, n.plain_text, n.color, n.pinned, n.updated_at
            from planner_note n
            join app_user u on u.id = n.author_id
            where n.id = :id
            """)
        .param("id", noteId)
        .query((rs, row) -> mapNote(rs, viewerId, canManage))
        .optional();
  }

  public PlannerNoteDto createNote(
      UUID authorId,
      boolean canManageCourse,
      UUID courseId,
      String visibility,
      String targetType,
      UUID targetId,
      LocalDate occurrenceDate,
      String title,
      String contentHtml,
      String contentJson,
      String plainText,
      String color,
      boolean pinned) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into planner_note
              (id, author_id, course_id, visibility, target_type, target_id, occurrence_date,
               title, content_html, content_json, plain_text, color, pinned, created_at, updated_at)
            values
              (:id, :authorId, cast(:courseId as uuid), :visibility, :targetType, :targetId,
               cast(:occurrenceDate as date), cast(:title as text), :contentHtml, :contentJson,
               :plainText, :color, :pinned, clock_timestamp(), clock_timestamp())
            """)
        .param("id", id)
        .param("authorId", authorId)
        .param("courseId", courseId)
        .param("visibility", visibility)
        .param("targetType", targetType)
        .param("targetId", targetId)
        .param("occurrenceDate", occurrenceDate)
        .param("title", title)
        .param("contentHtml", contentHtml)
        .param("contentJson", contentJson)
        .param("plainText", plainText)
        .param("color", color)
        .param("pinned", pinned)
        .update();
    return findNoteById(id, authorId, canManageCourse).orElseThrow();
  }

  public Optional<PlannerNoteDto> updateNote(
      UUID noteId,
      UUID viewerId,
      boolean canManageCourse,
      String title,
      String contentHtml,
      String contentJson,
      String plainText,
      String color,
      boolean pinned) {
    int updated =
        jdbc.sql(
                """
                update planner_note
                set title = cast(:title as text),
                    content_html = :contentHtml,
                    content_json = :contentJson,
                    plain_text = :plainText,
                    color = :color,
                    pinned = :pinned,
                    updated_at = clock_timestamp()
                where id = :id
                """)
            .param("title", title)
            .param("contentHtml", contentHtml)
            .param("contentJson", contentJson)
            .param("plainText", plainText)
            .param("color", color)
            .param("pinned", pinned)
            .param("id", noteId)
            .update();
    return updated > 0 ? findNoteById(noteId, viewerId, canManageCourse) : Optional.empty();
  }

  public boolean deleteNote(UUID noteId) {
    return jdbc.sql("delete from planner_note where id = :id").param("id", noteId).update() > 0;
  }

  public Map<String, NoteFlags> loadBatchedNoteFlags(UUID viewerId) {
    Map<String, NoteFlags> out = new HashMap<>();
    jdbc.sql(
            """
            select n.target_type, n.target_id, n.occurrence_date,
                   bool_or(n.visibility = 'class') as has_class,
                   bool_or(n.visibility = 'private' and n.author_id = :viewerId) as has_my,
                   count(*)::int as cnt
            from planner_note n
            left join student_course sc on sc.course_id = n.course_id and sc.user_id = :viewerId
            where (n.visibility = 'private' and n.author_id = :viewerId)
               or (n.visibility = 'class' and (n.course_id is null or sc.user_id is not null))
            group by n.target_type, n.target_id, n.occurrence_date
            """)
        .param("viewerId", viewerId)
        .query(
            (rs, row) -> {
              String tt = rs.getString("target_type");
              UUID tid = rs.getObject("target_id", UUID.class);
              LocalDate date = rs.getObject("occurrence_date", LocalDate.class);
              String key =
                  switch (tt) {
                    case "occurrence" -> "session:" + tid + ":" + date;
                    case "series" -> "series:" + tid;
                    case "course_event" -> "event:" + tid;
                    case "assignment" -> "assignment:" + tid;
                    case "personal_event" -> "personal:" + tid + ":" + date;
                    default -> tt + ":" + tid;
                  };
              out.put(
                  key,
                  new NoteFlags(
                      rs.getBoolean("has_class"),
                      rs.getBoolean("has_my"),
                      rs.getInt("cnt")));
              return null;
            })
        .list();
    return out;
  }

  // --- Collision Acknowledgements & Planner Settings ---

  public Set<String> listCollisionAcks(UUID userId) {
    return new HashSet<>(
        jdbc.sql("select key_a || '|' || key_b from collision_ack where user_id = :userId")
            .param("userId", userId)
            .query(String.class)
            .list());
  }

  public void upsertCollisionAck(UUID userId, String canonicalA, String canonicalB) {
    jdbc.sql(
            """
            insert into collision_ack (user_id, key_a, key_b)
            values (:userId, :keyA, :keyB)
            on conflict (user_id, key_a, key_b) do nothing
            """)
        .param("userId", userId)
        .param("keyA", canonicalA)
        .param("keyB", canonicalB)
        .update();
  }

  public void deleteCollisionAck(UUID userId, String canonicalA, String canonicalB) {
    jdbc.sql(
            "delete from collision_ack where user_id = :userId and key_a = :keyA and key_b = :keyB")
        .param("userId", userId)
        .param("keyA", canonicalA)
        .param("keyB", canonicalB)
        .update();
  }

  public PlannerSettingsDto getSettings(UUID userId) {
    return jdbc.sql(
            """
            select week_start_day, day_start_hour, day_end_hour, travel_buffer_min,
                   default_view, active_profile, profiles_json
            from user_planner_settings
            where user_id = :userId
            """)
        .param("userId", userId)
        .query(
            (rs, row) ->
                new PlannerSettingsDto(
                    rs.getShort("week_start_day"),
                    rs.getShort("day_start_hour"),
                    rs.getShort("day_end_hour"),
                    rs.getShort("travel_buffer_min"),
                    rs.getString("default_view"),
                    rs.getString("active_profile"),
                    rs.getString("profiles_json")))
        .optional()
        .orElseGet(
            () ->
                new PlannerSettingsDto(
                    (short) 6, (short) 8, (short) 22, (short) 15, "week", "full_week", "[]"));
  }

  public PlannerSettingsDto saveSettings(UUID userId, PlannerSettingsDto s) {
    jdbc.sql(
            """
            insert into user_planner_settings
              (user_id, week_start_day, day_start_hour, day_end_hour, travel_buffer_min,
               default_view, active_profile, profiles_json, updated_at)
            values
              (:userId, :weekStartDay, :dayStartHour, :dayEndHour, :travelBufferMin,
               :defaultView, :activeProfile, :profilesJson, clock_timestamp())
            on conflict (user_id) do update
              set week_start_day = excluded.week_start_day,
                  day_start_hour = excluded.day_start_hour,
                  day_end_hour = excluded.day_end_hour,
                  travel_buffer_min = excluded.travel_buffer_min,
                  default_view = excluded.default_view,
                  active_profile = excluded.active_profile,
                  profiles_json = excluded.profiles_json,
                  updated_at = clock_timestamp()
            """)
        .param("userId", userId)
        .param("weekStartDay", s.weekStartDay())
        .param("dayStartHour", s.dayStartHour())
        .param("dayEndHour", s.dayEndHour())
        .param("travelBufferMin", s.travelBufferMin())
        .param("defaultView", s.defaultView())
        .param("activeProfile", s.activeProfile())
        .param("profilesJson", s.profilesJson())
        .update();
    return getSettings(userId);
  }

  // --- Layer 5: Deadlines, Exams/Make-ups, Tasks, and Study Sessions ---

  public List<PlannerEventDto> loadDeadlineAndExamEvents(
      UUID student,
      TimetableDto collegeTimetable,
      TimetableDto studyTimetable,
      OffsetDateTime from,
      OffsetDateTime to,
      UUID courseId,
      OffsetDateTime now) {
    List<PlannerEventDto> out = new ArrayList<>();
    UUID collegeTtId = collegeTimetable != null ? collegeTimetable.id() : null;
    String collegeTtName = collegeTimetable != null ? collegeTimetable.name() : "College";
    boolean showCollege = collegeTimetable == null || collegeTimetable.visible();

    if (showCollege) {
      // Released assignments (sheets & labs)
      out.addAll(
          jdbc.sql(
                  """
                  select r.id, r.course_id, c.name as course_name, c.code as course_code,
                         c.class_id, ac.name as class_name, r.title, ra.due_at,
                         p.submitted_at, p.is_finished
                  from resource r
                  join resource_assignment ra on ra.resource_id = r.id
                  join course c on c.id = r.course_id
                  join student_course sc on sc.course_id = r.course_id and sc.user_id = :student
                  left join academic_class ac on ac.id = c.class_id
                  left join user_resource_progress p
                      on p.resource_id = r.id and p.user_id = :student
                  where r.is_released
                    and r.kind in ('sheet', 'lab')
                    and ra.due_at is not null
                    and ra.due_at >= :from and ra.due_at <= :to
                    and (cast(:courseId as uuid) is null or r.course_id = :courseId)
                  order by ra.due_at asc, r.id
                  """)
              .param("student", student)
              .param("from", from)
              .param("to", to)
              .param("courseId", courseId)
              .query(
                  (rs, row) -> {
                    UUID rid = rs.getObject("id", UUID.class);
                    UUID cid = rs.getObject("course_id", UUID.class);
                    OffsetDateTime dueAt = rs.getObject("due_at", OffsetDateTime.class);
                    OffsetDateTime sub = rs.getObject("submitted_at", OffsetDateTime.class);
                    boolean finished = rs.getBoolean("is_finished");
                    String status =
                        (sub != null || finished)
                            ? "submitted"
                            : (dueAt != null && dueAt.isBefore(now) ? "overdue" : "unsubmitted");
                    String key = "assignment:" + rid;
                    return new PlannerEventDto(
                        key,
                        key,
                        "deadline",
                        "assignment",
                        null,
                        rs.getString("title"),
                        cid,
                        rs.getString("course_name"),
                        rs.getString("course_code"),
                        rs.getObject("class_id", UUID.class),
                        rs.getString("class_name"),
                        collegeTtId,
                        collegeTtName,
                        "#d97706",
                        null,
                        null,
                        null,
                        null,
                        dueAt,
                        null,
                        dueAt != null ? dueAt.toLocalDate() : null,
                        false,
                        status,
                        "/classes/" + cid + "?tab=resources",
                        rid,
                        null,
                        null,
                        null,
                        null,
                        false,
                        null,
                        null,
                        null,
                        false,
                        null,
                        null,
                        false,
                        false,
                        0,
                        null,
                        null,
                        false,
                        "fixed",
                        true,
                        90);
                  })
              .list());

      // One-off exams, make-up lectures, and other course events
      out.addAll(
          jdbc.sql(
                  """
                  select e.id, e.course_id, c.name as course_name, c.code as course_code,
                         c.class_id, ac.name as class_name, e.kind, e.title, e.location,
                         e.starts_at, e.ends_at
                  from course_event e
                  join course c on c.id = e.course_id
                  join student_course sc on sc.course_id = e.course_id and sc.user_id = :student
                  left join academic_class ac on ac.id = c.class_id
                  where e.starts_at >= :from and e.starts_at <= :to
                    and (cast(:courseId as uuid) is null or e.course_id = :courseId)
                  order by e.starts_at asc, e.id
                  """)
              .param("student", student)
              .param("from", from)
              .param("to", to)
              .param("courseId", courseId)
              .query(
                  (rs, row) -> {
                    UUID eid = rs.getObject("id", UUID.class);
                    UUID cid = rs.getObject("course_id", UUID.class);
                    String kind = rs.getString("kind");
                    OffsetDateTime st = rs.getObject("starts_at", OffsetDateTime.class);
                    OffsetDateTime en = rs.getObject("ends_at", OffsetDateTime.class);
                    if (en == null && st != null) en = st.plusMinutes(90);
                    String key = "event:" + eid;
                    String color =
                        "exam".equals(kind)
                            ? "#dc2626"
                            : ("makeup".equals(kind) ? "#0f766e" : "#475569");
                    return new PlannerEventDto(
                        key,
                        key,
                        "college",
                        kind,
                        kind,
                        rs.getString("title"),
                        cid,
                        rs.getString("course_name"),
                        rs.getString("course_code"),
                        rs.getObject("class_id", UUID.class),
                        rs.getString("class_name"),
                        collegeTtId,
                        collegeTtName,
                        color,
                        null,
                        rs.getString("location"),
                        null,
                        null,
                        st,
                        en,
                        st != null ? st.toLocalDate() : null,
                        false,
                        "scheduled",
                        "/classes/" + cid,
                        null,
                        null,
                        null,
                        eid,
                        null,
                        false,
                        null,
                        null,
                        null,
                        false,
                        null,
                        null,
                        false,
                        false,
                        0,
                        null,
                        null,
                        false,
                        "fixed",
                        false,
                        100);
                  })
              .list());
    }

    boolean showStudy = studyTimetable == null || studyTimetable.visible();
    UUID studyTtId = studyTimetable != null ? studyTimetable.id() : null;
    String studyTtName = studyTimetable != null ? studyTimetable.name() : "Study";

    if (showStudy) {
      // Personal tasks with due dates and study sessions in one round trip
      out.addAll(
          jdbc.sql(
                  """
                  select 'task' as row_kind, t.id, t.course_id, c.name as course_name,
                         c.code as course_code, t.title, t.due_at as starts_at,
                         cast(null as timestamptz) as ends_at, t.status,
                         cast(null as integer) as planned_minutes
                  from personal_task t
                  left join course c on c.id = t.course_id
                  where t.user_id = :student
                    and t.due_at is not null
                    and t.due_at >= :from and t.due_at <= :to
                    and (cast(:courseId as uuid) is null or t.course_id = :courseId)
                  union all
                  select 'study' as row_kind, s.id, s.course_id, c.name as course_name,
                         c.code as course_code, s.title, s.starts_at, s.ends_at, s.status,
                         s.planned_minutes
                  from study_session s
                  left join course c on c.id = s.course_id
                  where s.user_id = :student
                    and s.status <> 'cancelled'
                    and s.starts_at >= :from and s.starts_at <= :to
                    and (cast(:courseId as uuid) is null or s.course_id = :courseId)
                  order by starts_at asc, id
                  """)
              .param("student", student)
              .param("from", from)
              .param("to", to)
              .param("courseId", courseId)
              .query(
                  (rs, row) -> {
                    String rowKind = rs.getString("row_kind");
                    UUID id = rs.getObject("id", UUID.class);
                    OffsetDateTime startsAt = rs.getObject("starts_at", OffsetDateTime.class);
                    if ("task".equals(rowKind)) {
                      String key = "task:" + id;
                      return new PlannerEventDto(
                          key,
                          key,
                          "deadline",
                          "task",
                          null,
                          rs.getString("title"),
                          rs.getObject("course_id", UUID.class),
                          rs.getString("course_name"),
                          rs.getString("course_code"),
                          null,
                          null,
                          studyTtId,
                          studyTtName,
                          "#7c3aed",
                          null,
                          null,
                          null,
                          null,
                          startsAt,
                          null,
                          startsAt != null ? startsAt.toLocalDate() : null,
                          false,
                          rs.getString("status"),
                          "/dashboard?tab=planner",
                          null,
                          id,
                          null,
                          null,
                          null,
                          false,
                          null,
                          null,
                          null,
                          false,
                          null,
                          null,
                          false,
                          false,
                          0,
                          null,
                          null,
                          true,
                          "flexible",
                          true,
                          40);
                    }
                    OffsetDateTime endsAt = rs.getObject("ends_at", OffsetDateTime.class);
                    if (endsAt == null && startsAt != null) {
                      endsAt = startsAt.plusMinutes(rs.getInt("planned_minutes"));
                    }
                    String key = "study:" + id;
                    return new PlannerEventDto(
                        key,
                        key,
                        "study",
                        "study",
                        null,
                        rs.getString("title"),
                        rs.getObject("course_id", UUID.class),
                        rs.getString("course_name"),
                        rs.getString("course_code"),
                        null,
                        null,
                        studyTtId,
                        studyTtName,
                        "#1d4ed8",
                        null,
                        null,
                        null,
                        null,
                        startsAt,
                        endsAt,
                        startsAt != null ? startsAt.toLocalDate() : null,
                        false,
                        rs.getString("status"),
                        "/dashboard?tab=planner",
                        null,
                        null,
                        null,
                        null,
                        null,
                        false,
                        null,
                        null,
                        null,
                        false,
                        null,
                        null,
                        false,
                        false,
                        0,
                        null,
                        null,
                        true,
                        "flexible",
                        false,
                        50);
                  })
              .list());
    }

    return out;
  }

  public int studyMinutesInRange(UUID student, OffsetDateTime from, OffsetDateTime to) {
    return jdbc.sql(
            """
            select coalesce(sum(coalesce(actual_minutes, planned_minutes)), 0)::int
            from study_session
            where user_id = :student
              and status <> 'cancelled'
              and starts_at >= :from and starts_at <= :to
            """)
        .param("student", student)
        .param("from", from)
        .param("to", to)
        .query(Integer.class)
        .single();
  }

  private static TimetableDto mapTimetable(ResultSet rs) throws SQLException {
    String token = rs.getString("ics_token");
    return new TimetableDto(
        rs.getObject("id", UUID.class),
        rs.getString("name"),
        rs.getString("color"),
        rs.getString("icon"),
        rs.getString("kind"),
        rs.getBoolean("is_system"),
        rs.getBoolean("visible"),
        rs.getShort("collision_priority"),
        rs.getBoolean("allow_overlap"),
        rs.getObject("default_reminder_min", Integer.class),
        "/api/v1/planner/ics/" + token + ".ics",
        rs.getShort("sort_order"));
  }

  private static PersonalEventDto mapPersonalEvent(
      ResultSet rs, List<PersonalEventExceptionDto> exceptions) throws SQLException {
    return new PersonalEventDto(
        rs.getObject("id", UUID.class),
        rs.getObject("timetable_id", UUID.class),
        rs.getString("timetable_name"),
        rs.getString("title"),
        rs.getString("notes"),
        rs.getString("location"),
        rs.getObject("starts_at", OffsetDateTime.class),
        rs.getObject("ends_at", OffsetDateTime.class),
        rs.getString("timezone"),
        rs.getBoolean("all_day"),
        rs.getString("rrule"),
        rs.getObject("rrule_until", LocalDate.class),
        rs.getString("flexibility"),
        rs.getObject("course_id", UUID.class),
        rs.getObject("task_id", UUID.class),
        rs.getString("color"),
        rs.getObject("reminder_min", Integer.class),
        exceptions);
  }

  private static AttendanceOverrideDto mapOverride(ResultSet rs) throws SQLException {
    return new AttendanceOverrideDto(
        rs.getObject("id", UUID.class),
        rs.getObject("series_id", UUID.class),
        rs.getString("scope"),
        rs.getObject("occurrence_date", LocalDate.class),
        rs.getString("action"),
        rs.getObject("replacement_event_id", UUID.class),
        rs.getString("reason"),
        rs.getObject("created_at", OffsetDateTime.class));
  }

  private static PlannerNoteDto mapNote(ResultSet rs, UUID viewerId, boolean canManageCourse)
      throws SQLException {
    UUID authorId = rs.getObject("author_id", UUID.class);
    String visibility = rs.getString("visibility");
    boolean canEdit =
        viewerId.equals(authorId) || ("class".equals(visibility) && canManageCourse);
    return new PlannerNoteDto(
        rs.getObject("id", UUID.class),
        authorId,
        rs.getString("author_name"),
        rs.getObject("course_id", UUID.class),
        visibility,
        rs.getString("target_type"),
        rs.getObject("target_id", UUID.class),
        rs.getObject("occurrence_date", LocalDate.class),
        rs.getString("title"),
        rs.getString("content_html"),
        rs.getString("content_json"),
        rs.getString("plain_text"),
        rs.getString("color"),
        rs.getBoolean("pinned"),
        canEdit,
        rs.getObject("updated_at", OffsetDateTime.class));
  }

  private static String generateIcsToken() {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
