package com.example.rafiq.dashboard.persistence;

import com.example.rafiq.dashboard.api.DashboardDtos.ActivityItem;
import com.example.rafiq.dashboard.api.DashboardDtos.CalendarEvent;
import com.example.rafiq.dashboard.api.DashboardDtos.WeeklySummary;
import com.example.rafiq.dashboard.service.CalendarExpander;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class DashboardQueries {

  public record CourseStats(
      UUID id,
      String name,
      String code,
      String status,
      int lecturesTotal,
      int lecturesOpened,
      int assignmentsTotal,
      int assignmentsDone,
      int overdueAssignments,
      OffsetDateTime nextDeadlineAt,
      String nextDeadlineTitle,
      boolean canManage) {}

  public record CourseOption(
      UUID id, String name, String code, String status, boolean canManage) {}

  public record StudyDay(LocalDate date, int minutes) {}

  private final JdbcClient jdbc;

  public DashboardQueries(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public List<CourseStats> courseStats(UUID student) {
    return jdbc.sql(
            """
            select
                c.id,
                c.name,
                c.code,
                c.status,
                coalesce(lec.total, 0)::int as lectures_total,
                coalesce(lec.opened, 0)::int as lectures_opened,
                coalesce(asg.total, 0)::int as assignments_total,
                coalesce(asg.done, 0)::int as assignments_done,
                coalesce(asg.overdue, 0)::int as assignments_overdue,
                nd.due_at as next_deadline_at,
                nd.title as next_deadline_title,
                (
                    exists (
                        select 1 from course_admin ca
                        where ca.course_id = c.id and ca.user_id = :student
                    )
                    or exists (
                        select 1
                        from class_leader cl
                        join course c2 on c2.class_id = cl.class_id
                        where c2.id = c.id and cl.user_id = :student
                    )
                    or exists (
                        select 1 from student_course sc2
                        where sc2.course_id = c.id
                          and sc2.user_id = :student
                          and sc2.class_role in ('LEADER', 'CO_LEADER', 'MODERATOR')
                    )
                ) as can_manage
            from course c
            join student_course sc on sc.course_id = c.id and sc.user_id = :student
            left join lateral (
                select
                    count(*) as total,
                    count(*) filter (
                        where p.current_page is not null or coalesce(p.is_finished, false)
                    ) as opened
                from resource r
                left join user_resource_progress p
                    on p.resource_id = r.id and p.user_id = :student
                where r.course_id = c.id
                  and r.is_released
                  and r.kind = 'lecture'
            ) lec on true
            left join lateral (
                select
                    count(*) as total,
                    count(*) filter (
                        where p.submitted_at is not null or coalesce(p.is_finished, false)
                    ) as done,
                    count(*) filter (
                        where p.submitted_at is null
                          and ra.due_at is not null
                          and ra.due_at < now()
                    ) as overdue
                from resource r
                join resource_assignment ra on ra.resource_id = r.id
                left join user_resource_progress p
                    on p.resource_id = r.id and p.user_id = :student
                where r.course_id = c.id
                  and r.is_released
                  and r.kind in ('sheet', 'lab')
            ) asg on true
            left join lateral (
                select r.title, ra.due_at
                from resource r
                join resource_assignment ra on ra.resource_id = r.id
                left join user_resource_progress p
                    on p.resource_id = r.id and p.user_id = :student
                where r.course_id = c.id
                  and r.is_released
                  and r.kind in ('sheet', 'lab')
                  and ra.due_at is not null
                  and ra.due_at >= now()
                  and p.submitted_at is null
                order by ra.due_at asc, r.id
                limit 1
            ) nd on true
            order by lower(c.name), c.id
            """)
        .param("student", student)
        .query(
            (rs, row) ->
                new CourseStats(
                    rs.getObject("id", UUID.class),
                    rs.getString("name"),
                    rs.getString("code"),
                    rs.getString("status"),
                    rs.getInt("lectures_total"),
                    rs.getInt("lectures_opened"),
                    rs.getInt("assignments_total"),
                    rs.getInt("assignments_done"),
                    rs.getInt("assignments_overdue"),
                    time(rs, "next_deadline_at"),
                    rs.getString("next_deadline_title"),
                    rs.getBoolean("can_manage")))
        .list();
  }

  public List<CourseOption> courseOptions(UUID student) {
    return jdbc.sql(
            """
            select
                c.id,
                c.name,
                c.code,
                c.status,
                (
                    exists (
                        select 1 from course_admin ca
                        where ca.course_id = c.id and ca.user_id = :student
                    )
                    or exists (
                        select 1
                        from class_leader cl
                        join course c2 on c2.class_id = cl.class_id
                        where c2.id = c.id and cl.user_id = :student
                    )
                    or exists (
                        select 1 from student_course sc2
                        where sc2.course_id = c.id
                          and sc2.user_id = :student
                          and sc2.class_role in ('LEADER', 'CO_LEADER', 'MODERATOR')
                    )
                ) as can_manage
            from course c
            join student_course sc on sc.course_id = c.id and sc.user_id = :student
            order by lower(c.name), c.id
            """)
        .param("student", student)
        .query(
            (rs, row) ->
                new CourseOption(
                    rs.getObject("id", UUID.class),
                    rs.getString("name"),
                    rs.getString("code"),
                    rs.getString("status"),
                    rs.getBoolean("can_manage")))
        .list();
  }

  public List<ActivityItem> recentActivity(UUID student) {
    return jdbc.sql(
            """
            select type, item_id, title, course_id, course_name, occurred_at
            from (
                select
                    'resource_opened' as type,
                    r.id as item_id,
                    r.title,
                    c.id as course_id,
                    c.name as course_name,
                    greatest(p.updated_at, coalesce(p.submitted_at, p.updated_at)) as occurred_at
                from user_resource_progress p
                join resource r on r.id = p.resource_id
                join course c on c.id = r.course_id
                join student_course sc on sc.course_id = r.course_id and sc.user_id = :student
                where p.user_id = :student and r.is_released
                union all
                select
                    'bookmark',
                    r.id,
                    r.title,
                    c.id,
                    c.name,
                    b.created_at
                from resource_bookmark b
                join resource r on r.id = b.resource_id
                join course c on c.id = r.course_id
                join student_course sc on sc.course_id = r.course_id and sc.user_id = :student
                where b.user_id = :student and r.is_released
                union all
                select
                    'study_session',
                    s.id,
                    s.title,
                    s.course_id,
                    c.name,
                    s.updated_at
                from study_session s
                left join course c on c.id = s.course_id
                where s.user_id = :student and s.status = 'completed'
                union all
                select
                    'task_completed',
                    t.id,
                    t.title,
                    t.course_id,
                    c.name,
                    t.updated_at
                from personal_task t
                left join course c on c.id = t.course_id
                where t.user_id = :student and t.status = 'done'
            ) activity
            order by occurred_at desc nulls last
            limit 12
            """)
        .param("student", student)
        .query(
            (rs, row) -> {
              String type = rs.getString("type");
              UUID itemId = rs.getObject("item_id", UUID.class);
              UUID courseId = rs.getObject("course_id", UUID.class);
              OffsetDateTime occurredAt = time(rs, "occurred_at");
              String href =
                  ("study_session".equals(type) || "task_completed".equals(type))
                      ? "/dashboard?tab=planner"
                      : courseId == null ? "/resources" : "/classes/" + courseId + "?tab=resources";
              String id =
                  type
                      + ":"
                      + itemId
                      + (occurredAt == null ? "" : ":" + occurredAt.toInstant());
              return new ActivityItem(
                  id,
                  type,
                  rs.getString("title"),
                  courseId,
                  rs.getString("course_name"),
                  href,
                  occurredAt);
            })
        .list();
  }

  public List<StudyDay> studyDays(UUID student, OffsetDateTime from) {
    return jdbc.sql(
            """
            select (starts_at at time zone 'UTC')::date as day,
                   coalesce(sum(coalesce(actual_minutes, planned_minutes)), 0)::int as minutes
            from study_session
            where user_id = :student
              and status = 'completed'
              and starts_at >= :from
            group by 1
            order by 1
            """)
        .param("student", student)
        .param("from", from)
        .query(
            (rs, row) -> new StudyDay(rs.getObject("day", LocalDate.class), rs.getInt("minutes")))
        .list();
  }

  public int weeklyGoal(UUID student) {
    return jdbc.sql("select weekly_minutes from study_goal where user_id = :student")
        .param("student", student)
        .query(Integer.class)
        .optional()
        .orElse(300);
  }

  public WeeklySummary weeklySummary(
      UUID student, OffsetDateTime weekStart, OffsetDateTime weekEnd, long activityCount) {
    return jdbc.sql(
            """
            select
                coalesce((
                    select sum(coalesce(actual_minutes, planned_minutes))
                    from study_session
                    where user_id = :student and status = 'completed'
                      and starts_at >= :weekStart and starts_at < :weekEnd
                ), 0)::int as study_minutes,
                coalesce((
                    select sum(coalesce(actual_minutes, planned_minutes))
                    from study_session
                    where user_id = :student and status = 'completed'
                      and starts_at >= :prevStart and starts_at < :weekStart
                ), 0)::int as previous_study_minutes,
                (
                    select count(*) from study_session
                    where user_id = :student and status = 'completed'
                      and starts_at >= :weekStart and starts_at < :weekEnd
                )::int as sessions,
                (
                    select count(*) from personal_task
                    where user_id = :student and status = 'done'
                      and updated_at >= :weekStart and updated_at < :weekEnd
                )::int as tasks_completed,
                (
                    select count(*)
                    from user_resource_progress p
                    join resource r on r.id = p.resource_id
                    join student_course sc on sc.course_id = r.course_id and sc.user_id = :student
                    where p.user_id = :student
                      and p.submitted_at >= :weekStart and p.submitted_at < :weekEnd
                )::int as assignments_submitted
            """)
        .param("student", student)
        .param("weekStart", weekStart)
        .param("weekEnd", weekEnd)
        .param("prevStart", weekStart.minusDays(7))
        .query(
            (rs, row) ->
                new WeeklySummary(
                    rs.getInt("study_minutes"),
                    rs.getInt("previous_study_minutes"),
                    rs.getInt("sessions"),
                    rs.getInt("tasks_completed"),
                    rs.getInt("assignments_submitted"),
                    (int) activityCount))
        .single();
  }

  public List<CalendarExpander.LectureSlot> lectureSlots(UUID student, UUID courseId) {
    return jdbc.sql(
            """
            select s.id, s.course_id, c.name as course_name, c.code as course_code,
                   s.title, s.location, s.day_of_week, s.start_time, s.end_time,
                   s.timezone, s.valid_from, s.valid_until
            from course_lecture_schedule s
            join course c on c.id = s.course_id
            join student_course sc on sc.course_id = s.course_id and sc.user_id = :student
            where (cast(:courseId as uuid) is null or s.course_id = :courseId)
            order by s.course_id, s.day_of_week, s.start_time, s.id
            """)
        .param("student", student)
        .param("courseId", courseId)
        .query(
            (rs, row) ->
                new CalendarExpander.LectureSlot(
                    rs.getObject("id", UUID.class),
                    rs.getObject("course_id", UUID.class),
                    rs.getString("course_name"),
                    rs.getString("course_code"),
                    rs.getString("title"),
                    rs.getString("location"),
                    rs.getInt("day_of_week"),
                    localTime(rs, "start_time"),
                    localTime(rs, "end_time"),
                    CalendarExpander.safeZone(rs.getString("timezone")),
                    rs.getObject("valid_from", LocalDate.class),
                    rs.getObject("valid_until", LocalDate.class)))
        .list();
  }

  public List<CalendarEvent> assignmentEvents(
      UUID student, OffsetDateTime from, OffsetDateTime to, UUID courseId, OffsetDateTime now) {
    return jdbc.sql(
            """
            select r.id, r.course_id, c.name as course_name, c.code as course_code,
                   r.title, ra.due_at, r.resource_url, p.submitted_at
            from resource r
            join resource_assignment ra on ra.resource_id = r.id
            join course c on c.id = r.course_id
            join student_course sc on sc.course_id = r.course_id and sc.user_id = :student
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
              UUID resourceId = rs.getObject("id", UUID.class);
              UUID course = rs.getObject("course_id", UUID.class);
              OffsetDateTime dueAt = time(rs, "due_at");
              OffsetDateTime submittedAt = time(rs, "submitted_at");
              String status =
                  submittedAt != null
                      ? "submitted"
                      : (dueAt != null && dueAt.isBefore(now) ? "overdue" : "unsubmitted");
              return new CalendarEvent(
                  "assignment:" + resourceId,
                  "assignment",
                  rs.getString("title"),
                  course,
                  rs.getString("course_name"),
                  rs.getString("course_code"),
                  dueAt,
                  null,
                  false,
                  null,
                  status,
                  "/classes/" + course + "?tab=resources",
                  resourceId,
                  null,
                  null,
                  null);
            })
        .list();
  }

  public List<CalendarEvent> courseEvents(
      UUID student, OffsetDateTime from, OffsetDateTime to, UUID courseId) {
    return jdbc.sql(
            """
            select e.id, e.course_id, c.name as course_name, c.code as course_code,
                   e.kind, e.title, e.description, e.location, e.starts_at, e.ends_at
            from course_event e
            join course c on c.id = e.course_id
            join student_course sc on sc.course_id = e.course_id and sc.user_id = :student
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
              UUID id = rs.getObject("id", UUID.class);
              UUID course = rs.getObject("course_id", UUID.class);
              String kind = rs.getString("kind");
              return new CalendarEvent(
                  "event:" + id,
                  "exam".equals(kind) ? "exam" : "other",
                  rs.getString("title"),
                  course,
                  rs.getString("course_name"),
                  rs.getString("course_code"),
                  time(rs, "starts_at"),
                  time(rs, "ends_at"),
                  false,
                  rs.getString("location"),
                  "scheduled",
                  "/classes/" + course + "?tab=resources",
                  null,
                  null,
                  null,
                  id);
            })
        .list();
  }

  public List<CalendarEvent> taskEvents(
      UUID student, OffsetDateTime from, OffsetDateTime to, UUID courseId) {
    return jdbc.sql(
            """
            select t.id, t.course_id, c.name as course_name, c.code as course_code,
                   t.title, t.due_at, t.status
            from personal_task t
            left join course c on c.id = t.course_id
            where t.user_id = :student
              and t.due_at is not null
              and t.due_at >= :from and t.due_at <= :to
              and (cast(:courseId as uuid) is null or t.course_id = :courseId)
            order by t.due_at asc, t.id
            """)
        .param("student", student)
        .param("from", from)
        .param("to", to)
        .param("courseId", courseId)
        .query(
            (rs, row) -> {
              UUID id = rs.getObject("id", UUID.class);
              return new CalendarEvent(
                  "task:" + id,
                  "task",
                  rs.getString("title"),
                  rs.getObject("course_id", UUID.class),
                  rs.getString("course_name"),
                  rs.getString("course_code"),
                  time(rs, "due_at"),
                  null,
                  false,
                  null,
                  rs.getString("status"),
                  "/dashboard?tab=planner&task=" + id,
                  null,
                  id,
                  null,
                  null);
            })
        .list();
  }

  public List<CalendarEvent> sessionEvents(
      UUID student, OffsetDateTime from, OffsetDateTime to, UUID courseId) {
    return jdbc.sql(
            """
            select s.id, s.course_id, c.name as course_name, c.code as course_code,
                   s.title, s.starts_at, s.ends_at, s.status, s.planned_minutes
            from study_session s
            left join course c on c.id = s.course_id
            where s.user_id = :student
              and s.status <> 'cancelled'
              and s.starts_at >= :from and s.starts_at <= :to
              and (cast(:courseId as uuid) is null or s.course_id = :courseId)
            order by s.starts_at asc, s.id
            """)
        .param("student", student)
        .param("from", from)
        .param("to", to)
        .param("courseId", courseId)
        .query(
            (rs, row) -> {
              UUID id = rs.getObject("id", UUID.class);
              OffsetDateTime startsAt = time(rs, "starts_at");
              OffsetDateTime endsAt = time(rs, "ends_at");
              if (endsAt == null && startsAt != null) {
                endsAt = startsAt.plusMinutes(rs.getInt("planned_minutes"));
              }
              return new CalendarEvent(
                  "study:" + id,
                  "study",
                  rs.getString("title"),
                  rs.getObject("course_id", UUID.class),
                  rs.getString("course_name"),
                  rs.getString("course_code"),
                  startsAt,
                  endsAt,
                  false,
                  null,
                  rs.getString("status"),
                  "/dashboard?tab=planner",
                  null,
                  null,
                  null,
                  null);
            })
        .list();
  }

  public long activityCountBetween(
      UUID student, OffsetDateTime from, OffsetDateTime to) {
    return jdbc.sql(
            """
            select
              (
                select count(*)
                from user_resource_progress p
                join resource r on r.id = p.resource_id
                join student_course sc on sc.course_id = r.course_id and sc.user_id = :student
                where p.user_id = :student and p.updated_at >= :from and p.updated_at < :to
              )
              + (
                select count(*)
                from resource_bookmark b
                join resource r on r.id = b.resource_id
                join student_course sc on sc.course_id = r.course_id and sc.user_id = :student
                where b.user_id = :student and b.created_at >= :from and b.created_at < :to
              )
              + (
                select count(*)
                from study_session
                where user_id = :student and status = 'completed'
                  and starts_at >= :from and starts_at < :to
              )
              + (
                select count(*)
                from personal_task
                where user_id = :student and status = 'done'
                  and updated_at >= :from and updated_at < :to
              )
            """)
        .param("student", student)
        .param("from", from)
        .param("to", to)
        .query(Long.class)
        .single();
  }

  private static OffsetDateTime time(ResultSet rs, String column) throws SQLException {
    return rs.getObject(column, OffsetDateTime.class);
  }

  private static LocalTime localTime(ResultSet rs, String column) throws SQLException {
    Time value = rs.getTime(column);
    return value == null ? null : value.toLocalTime();
  }

  private static LocalDate date(ResultSet rs, String column) throws SQLException {
    Date value = rs.getDate(column);
    return value == null ? null : value.toLocalDate();
  }

  public static OffsetDateTime utcDayStart(LocalDate date) {
    return date.atStartOfDay().atOffset(ZoneOffset.UTC);
  }
}
