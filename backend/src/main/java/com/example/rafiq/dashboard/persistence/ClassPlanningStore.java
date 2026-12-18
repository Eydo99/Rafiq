package com.example.rafiq.dashboard.persistence;

import com.example.rafiq.dashboard.api.DashboardDtos.AssignmentItem;
import com.example.rafiq.dashboard.api.DashboardDtos.CourseEventItem;
import com.example.rafiq.dashboard.api.DashboardDtos.LectureSchedule;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ClassPlanningStore {
  private static final String SCHEDULE_SELECT =
      """
      select id, course_id, title, location, day_of_week, start_time, end_time,
             timezone, valid_from, valid_until, created_at, updated_at
      from course_lecture_schedule
      """;
  private static final String EVENT_SELECT =
      """
      select id, course_id, kind, title, description, location,
             starts_at, ends_at, created_at, updated_at
      from course_event
      """;
  private static final String ASSIGNMENT_SELECT =
      """
      select r.id, r.course_id, r.kind, r.title, r.resource_url, ra.due_at, r.is_released,
             r.created_at, r.updated_at
      from resource r
      join resource_assignment ra on ra.resource_id = r.id
      where r.course_id = :courseId and r.kind in ('sheet', 'lab')
      """;

  private final JdbcClient jdbc;

  public ClassPlanningStore(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public List<LectureSchedule> lectureSchedules(UUID courseId) {
    return jdbc.sql(
            SCHEDULE_SELECT
                + """
                where course_id = :courseId
                order by day_of_week, start_time, id
                """)
        .param("courseId", courseId)
        .query((rs, row) -> mapSchedule(rs))
        .list();
  }

  public Optional<LectureSchedule> findLectureSchedule(UUID courseId, UUID scheduleId) {
    return jdbc.sql(SCHEDULE_SELECT + "\nwhere course_id = :courseId and id = :scheduleId")
        .param("courseId", courseId)
        .param("scheduleId", scheduleId)
        .query((rs, row) -> mapSchedule(rs))
        .optional();
  }

  public LectureSchedule createLectureSchedule(
      UUID courseId,
      UUID createdBy,
      String title,
      String location,
      int dayOfWeek,
      LocalTime startTime,
      LocalTime endTime,
      String timezone,
      LocalDate validFrom,
      LocalDate validUntil) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into course_lecture_schedule
              (id, course_id, title, location, day_of_week, start_time, end_time,
               timezone, valid_from, valid_until, created_by)
            values
              (:id, :courseId, :title, cast(:location as text), :dayOfWeek,
               :startTime, :endTime, :timezone, :validFrom, cast(:validUntil as date),
               :createdBy)
            """)
        .param("id", id)
        .param("courseId", courseId)
        .param("title", title)
        .param("location", location)
        .param("dayOfWeek", dayOfWeek)
        .param("startTime", Time.valueOf(startTime))
        .param("endTime", Time.valueOf(endTime))
        .param("timezone", timezone)
        .param("validFrom", validFrom)
        .param("validUntil", validUntil)
        .param("createdBy", createdBy)
        .update();
    jdbc.sql(
            """
            insert into class_session_series
              (id, course_id, session_type, title, location, day_of_week, start_time, end_time,
               timezone, week_pattern, status, version, valid_from, valid_until, created_by)
            values
              (:id, :courseId, 'lecture', :title, cast(:location as text), :dayOfWeek,
               :startTime, :endTime, :timezone, 'all', 'published', 1, :validFrom,
               cast(:validUntil as date), :createdBy)
            on conflict (id) do nothing
            """)
        .param("id", id)
        .param("courseId", courseId)
        .param("title", title)
        .param("location", location)
        .param("dayOfWeek", dayOfWeek)
        .param("startTime", Time.valueOf(startTime))
        .param("endTime", Time.valueOf(endTime))
        .param("timezone", timezone)
        .param("validFrom", validFrom)
        .param("validUntil", validUntil)
        .param("createdBy", createdBy)
        .update();
    jdbc.sql(
            """
            insert into class_session_version
              (series_id, version, effective_from, effective_until, session_type, title,
               location, day_of_week, start_time, end_time, timezone, week_pattern)
            values
              (:id, 1, :validFrom, cast(:validUntil as date), 'lecture', :title,
               cast(:location as text), :dayOfWeek, :startTime, :endTime, :timezone, 'all')
            on conflict (series_id, version) do nothing
            """)
        .param("id", id)
        .param("title", title)
        .param("location", location)
        .param("dayOfWeek", dayOfWeek)
        .param("startTime", Time.valueOf(startTime))
        .param("endTime", Time.valueOf(endTime))
        .param("timezone", timezone)
        .param("validFrom", validFrom)
        .param("validUntil", validUntil)
        .update();
    return findLectureSchedule(courseId, id)
        .orElseThrow(() -> new IllegalStateException("Created lecture schedule was not found"));
  }

  public Optional<LectureSchedule> updateLectureSchedule(
      UUID courseId,
      UUID scheduleId,
      String title,
      String location,
      int dayOfWeek,
      LocalTime startTime,
      LocalTime endTime,
      String timezone,
      LocalDate validFrom,
      LocalDate validUntil) {
    int updated =
        jdbc.sql(
                """
                update course_lecture_schedule
                set title = :title,
                    location = cast(:location as text),
                    day_of_week = :dayOfWeek,
                    start_time = :startTime,
                    end_time = :endTime,
                    timezone = :timezone,
                    valid_from = :validFrom,
                    valid_until = cast(:validUntil as date),
                    updated_at = clock_timestamp()
                where id = :scheduleId and course_id = :courseId
                """)
            .param("title", title)
            .param("location", location)
            .param("dayOfWeek", dayOfWeek)
            .param("startTime", Time.valueOf(startTime))
            .param("endTime", Time.valueOf(endTime))
            .param("timezone", timezone)
            .param("validFrom", validFrom)
            .param("validUntil", validUntil)
            .param("scheduleId", scheduleId)
            .param("courseId", courseId)
            .update();
    if (updated == 0) return Optional.empty();
    jdbc.sql(
            """
            update class_session_series
            set title = :title,
                location = cast(:location as text),
                day_of_week = :dayOfWeek,
                start_time = :startTime,
                end_time = :endTime,
                timezone = :timezone,
                valid_from = :validFrom,
                valid_until = cast(:validUntil as date),
                updated_at = clock_timestamp()
            where id = :scheduleId and course_id = :courseId
            """)
        .param("title", title)
        .param("location", location)
        .param("dayOfWeek", dayOfWeek)
        .param("startTime", Time.valueOf(startTime))
        .param("endTime", Time.valueOf(endTime))
        .param("timezone", timezone)
        .param("validFrom", validFrom)
        .param("validUntil", validUntil)
        .param("scheduleId", scheduleId)
        .param("courseId", courseId)
        .update();
    jdbc.sql(
            """
            update class_session_version
            set title = :title,
                location = cast(:location as text),
                day_of_week = :dayOfWeek,
                start_time = :startTime,
                end_time = :endTime,
                timezone = :timezone,
                effective_from = :validFrom,
                effective_until = cast(:validUntil as date)
            where series_id = :scheduleId and version = (
                select max(v.version) from class_session_version v where v.series_id = :scheduleId
            )
            """)
        .param("title", title)
        .param("location", location)
        .param("dayOfWeek", dayOfWeek)
        .param("startTime", Time.valueOf(startTime))
        .param("endTime", Time.valueOf(endTime))
        .param("timezone", timezone)
        .param("validFrom", validFrom)
        .param("validUntil", validUntil)
        .param("scheduleId", scheduleId)
        .update();
    return findLectureSchedule(courseId, scheduleId);
  }

  public boolean deleteLectureSchedule(UUID courseId, UUID scheduleId) {
    jdbc.sql("delete from class_session_series where id = :scheduleId and course_id = :courseId")
        .param("scheduleId", scheduleId)
        .param("courseId", courseId)
        .update();
    return jdbc.sql(
                "delete from course_lecture_schedule where id = :scheduleId and course_id = :courseId")
            .param("scheduleId", scheduleId)
            .param("courseId", courseId)
            .update()
        > 0;
  }

  public List<CourseEventItem> courseEvents(UUID courseId) {
    return jdbc.sql(
            EVENT_SELECT
                + """
                where course_id = :courseId
                order by starts_at asc, id
                """)
        .param("courseId", courseId)
        .query((rs, row) -> mapEvent(rs))
        .list();
  }

  public Optional<CourseEventItem> findCourseEvent(UUID courseId, UUID eventId) {
    return jdbc.sql(EVENT_SELECT + "\nwhere course_id = :courseId and id = :eventId")
        .param("courseId", courseId)
        .param("eventId", eventId)
        .query((rs, row) -> mapEvent(rs))
        .optional();
  }

  public CourseEventItem createCourseEvent(
      UUID courseId,
      UUID createdBy,
      String kind,
      String title,
      String description,
      String location,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into course_event
              (id, course_id, kind, title, description, location, starts_at, ends_at, created_by)
            values
              (:id, :courseId, :kind, :title, cast(:description as text),
               cast(:location as text), :startsAt, cast(:endsAt as timestamptz), :createdBy)
            """)
        .param("id", id)
        .param("courseId", courseId)
        .param("kind", kind)
        .param("title", title)
        .param("description", description)
        .param("location", location)
        .param("startsAt", startsAt)
        .param("endsAt", endsAt)
        .param("createdBy", createdBy)
        .update();
    return findCourseEvent(courseId, id)
        .orElseThrow(() -> new IllegalStateException("Created course event was not found"));
  }

  public Optional<CourseEventItem> updateCourseEvent(
      UUID courseId,
      UUID eventId,
      String kind,
      String title,
      String description,
      String location,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt) {
    int updated =
        jdbc.sql(
                """
                update course_event
                set kind = :kind,
                    title = :title,
                    description = cast(:description as text),
                    location = cast(:location as text),
                    starts_at = :startsAt,
                    ends_at = cast(:endsAt as timestamptz),
                    updated_at = clock_timestamp()
                where id = :eventId and course_id = :courseId
                """)
            .param("kind", kind)
            .param("title", title)
            .param("description", description)
            .param("location", location)
            .param("startsAt", startsAt)
            .param("endsAt", endsAt)
            .param("eventId", eventId)
            .param("courseId", courseId)
            .update();
    if (updated == 0) return Optional.empty();
    return findCourseEvent(courseId, eventId);
  }

  public boolean deleteCourseEvent(UUID courseId, UUID eventId) {
    return jdbc.sql("delete from course_event where id = :eventId and course_id = :courseId")
            .param("eventId", eventId)
            .param("courseId", courseId)
            .update()
        > 0;
  }

  public List<AssignmentItem> assignments(UUID courseId) {
    return jdbc.sql(
            ASSIGNMENT_SELECT
                + """
                order by ra.due_at asc nulls last, lower(r.title), r.id
                """)
        .param("courseId", courseId)
        .query((rs, row) -> mapAssignment(rs))
        .list();
  }

  public Optional<AssignmentItem> findAssignment(UUID courseId, UUID resourceId) {
    return jdbc.sql(ASSIGNMENT_SELECT + "\nand r.id = :resourceId")
        .param("courseId", courseId)
        .param("resourceId", resourceId)
        .query((rs, row) -> mapAssignment(rs))
        .optional();
  }

  public AssignmentItem createAssignment(
      UUID courseId,
      String kind,
      String title,
      String resourceUrl,
      OffsetDateTime dueAt,
      boolean released) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into resource
              (id, course_id, kind, title, resource_url, submission_url, is_released, owner_user_id)
            values
              (:id, :courseId, :kind, :title, cast(:resourceUrl as text), null, :released, null)
            """)
        .param("id", id)
        .param("courseId", courseId)
        .param("kind", kind)
        .param("title", title)
        .param("resourceUrl", resourceUrl)
        .param("released", released)
        .update();
    jdbc.sql(
            """
            insert into resource_assignment (resource_id, due_at)
            values (:resourceId, cast(:dueAt as timestamptz))
            """)
        .param("resourceId", id)
        .param("dueAt", dueAt)
        .update();
    return findAssignment(courseId, id)
        .orElseThrow(() -> new IllegalStateException("Created assignment was not found"));
  }

  public Optional<AssignmentItem> updateAssignment(
      UUID courseId,
      UUID resourceId,
      String kind,
      String title,
      String resourceUrl,
      OffsetDateTime dueAt,
      boolean released) {
    int updated =
        jdbc.sql(
                """
                update resource
                set kind = :kind,
                    title = :title,
                    resource_url = cast(:resourceUrl as text),
                    is_released = :released,
                    updated_at = clock_timestamp()
                where id = :resourceId
                  and course_id = :courseId
                  and kind in ('sheet', 'lab')
                """)
            .param("kind", kind)
            .param("title", title)
            .param("resourceUrl", resourceUrl)
            .param("released", released)
            .param("resourceId", resourceId)
            .param("courseId", courseId)
            .update();
    if (updated == 0) return Optional.empty();
    jdbc.sql(
            """
            insert into resource_assignment (resource_id, due_at)
            values (:resourceId, cast(:dueAt as timestamptz))
            on conflict (resource_id) do update set due_at = excluded.due_at
            """)
        .param("resourceId", resourceId)
        .param("dueAt", dueAt)
        .update();
    return findAssignment(courseId, resourceId);
  }

  public boolean deleteAssignment(UUID courseId, UUID resourceId) {
    return jdbc.sql(
                """
                delete from resource
                where id = :resourceId
                  and course_id = :courseId
                  and kind in ('sheet', 'lab')
                """)
            .param("resourceId", resourceId)
            .param("courseId", courseId)
            .update()
        > 0;
  }

  private static LectureSchedule mapSchedule(ResultSet rs) throws SQLException {
    return new LectureSchedule(
        rs.getObject("id", UUID.class),
        rs.getObject("course_id", UUID.class),
        rs.getString("title"),
        rs.getString("location"),
        rs.getShort("day_of_week"),
        formatTime(rs.getTime("start_time")),
        formatTime(rs.getTime("end_time")),
        rs.getString("timezone"),
        rs.getObject("valid_from", LocalDate.class),
        rs.getObject("valid_until", LocalDate.class),
        time(rs, "updated_at"));
  }

  private static CourseEventItem mapEvent(ResultSet rs) throws SQLException {
    return new CourseEventItem(
        rs.getObject("id", UUID.class),
        rs.getObject("course_id", UUID.class),
        rs.getString("kind"),
        rs.getString("title"),
        rs.getString("description"),
        rs.getString("location"),
        time(rs, "starts_at"),
        time(rs, "ends_at"));
  }

  private static AssignmentItem mapAssignment(ResultSet rs) throws SQLException {
    return new AssignmentItem(
        rs.getObject("id", UUID.class),
        rs.getObject("course_id", UUID.class),
        rs.getString("kind"),
        rs.getString("title"),
        rs.getString("resource_url"),
        time(rs, "due_at"),
        rs.getBoolean("is_released"));
  }

  private static String formatTime(Time time) {
    if (time == null) return null;
    LocalTime value = time.toLocalTime();
    return value.getSecond() == 0 ? value.toString() : value.withSecond(0).toString();
  }

  private static OffsetDateTime time(ResultSet rs, String column) throws SQLException {
    return rs.getObject(column, OffsetDateTime.class);
  }
}
