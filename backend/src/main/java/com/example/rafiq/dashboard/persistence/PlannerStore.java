package com.example.rafiq.dashboard.persistence;

import com.example.rafiq.dashboard.api.DashboardDtos.StudySession;
import com.example.rafiq.dashboard.api.DashboardDtos.Task;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PlannerStore {
  private static final String TASK_SELECT =
      """
      select t.id, t.course_id, c.name as course_name, t.title, t.notes, t.due_at,
             t.priority, t.status, t.estimated_minutes, t.created_at, t.updated_at
      from personal_task t
      left join course c on c.id = t.course_id
      """;
  private static final String SESSION_SELECT =
      """
      select s.id, s.course_id, c.name as course_name, s.task_id, s.title,
             s.starts_at, s.ends_at, s.planned_minutes, s.actual_minutes,
             s.status, s.created_at, s.updated_at
      from study_session s
      left join course c on c.id = s.course_id
      """;

  private final JdbcClient jdbc;

  public PlannerStore(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public List<Task> tasks(UUID userId, String status, UUID courseId) {
    return jdbc.sql(
            TASK_SELECT
                + """
                where t.user_id = :userId
                  and (cast(:status as text) is null or t.status = :status)
                  and (cast(:courseId as uuid) is null or t.course_id = :courseId)
                order by
                    case t.status when 'todo' then 0 when 'in_progress' then 1 else 2 end,
                    t.due_at asc nulls last,
                    t.created_at desc, t.id
                """)
        .param("userId", userId)
        .param("status", status)
        .param("courseId", courseId)
        .query((rs, row) -> mapTask(rs))
        .list();
  }

  public Optional<Task> findTask(UUID userId, UUID taskId) {
    return jdbc.sql(TASK_SELECT + "\nwhere t.user_id = :userId and t.id = :taskId")
        .param("userId", userId)
        .param("taskId", taskId)
        .query((rs, row) -> mapTask(rs))
        .optional();
  }

  public Task createTask(
      UUID userId,
      UUID courseId,
      String title,
      String notes,
      OffsetDateTime dueAt,
      String priority,
      Integer estimatedMinutes) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into personal_task
              (id, user_id, course_id, title, notes, due_at, priority, status, estimated_minutes)
            values
              (:id, :userId, cast(:courseId as uuid), :title, cast(:notes as text),
               cast(:dueAt as timestamptz), :priority, 'todo', cast(:estimatedMinutes as integer))
            """)
        .param("id", id)
        .param("userId", userId)
        .param("courseId", courseId)
        .param("title", title)
        .param("notes", notes)
        .param("dueAt", dueAt)
        .param("priority", priority)
        .param("estimatedMinutes", estimatedMinutes)
        .update();
    return findTask(userId, id)
        .orElseThrow(() -> new IllegalStateException("Created task was not found"));
  }

  public Optional<Task> updateTask(
      UUID userId,
      UUID taskId,
      UUID courseId,
      String title,
      String notes,
      OffsetDateTime dueAt,
      String priority,
      String status,
      Integer estimatedMinutes) {
    int updated =
        jdbc.sql(
                """
                update personal_task
                set course_id = cast(:courseId as uuid),
                    title = :title,
                    notes = cast(:notes as text),
                    due_at = cast(:dueAt as timestamptz),
                    priority = :priority,
                    status = :status,
                    estimated_minutes = cast(:estimatedMinutes as integer),
                    updated_at = clock_timestamp()
                where id = :taskId and user_id = :userId
                """)
            .param("courseId", courseId)
            .param("title", title)
            .param("notes", notes)
            .param("dueAt", dueAt)
            .param("priority", priority)
            .param("status", status)
            .param("estimatedMinutes", estimatedMinutes)
            .param("taskId", taskId)
            .param("userId", userId)
            .update();
    if (updated == 0) return Optional.empty();
    return findTask(userId, taskId);
  }

  public boolean deleteTask(UUID userId, UUID taskId) {
    return jdbc.sql("delete from personal_task where id = :taskId and user_id = :userId")
            .param("taskId", taskId)
            .param("userId", userId)
            .update()
        > 0;
  }

  public List<StudySession> sessions(
      UUID userId, OffsetDateTime from, OffsetDateTime to, UUID courseId) {
    return jdbc.sql(
            SESSION_SELECT
                + """
                where s.user_id = :userId
                  and (cast(:fromAt as timestamptz) is null or s.starts_at >= :fromAt)
                  and (cast(:toAt as timestamptz) is null or s.starts_at <= :toAt)
                  and (cast(:courseId as uuid) is null or s.course_id = :courseId)
                order by s.starts_at desc, s.id
                limit 200
                """)
        .param("userId", userId)
        .param("fromAt", from)
        .param("toAt", to)
        .param("courseId", courseId)
        .query((rs, row) -> mapSession(rs))
        .list();
  }

  public Optional<StudySession> findSession(UUID userId, UUID sessionId) {
    return jdbc.sql(SESSION_SELECT + "\nwhere s.user_id = :userId and s.id = :sessionId")
        .param("userId", userId)
        .param("sessionId", sessionId)
        .query((rs, row) -> mapSession(rs))
        .optional();
  }

  public StudySession createSession(
      UUID userId,
      UUID courseId,
      UUID taskId,
      String title,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      int plannedMinutes) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into study_session
              (id, user_id, course_id, task_id, title, starts_at, ends_at, planned_minutes, status)
            values
              (:id, :userId, cast(:courseId as uuid), cast(:taskId as uuid), :title,
               :startsAt, cast(:endsAt as timestamptz), :plannedMinutes, 'planned')
            """)
        .param("id", id)
        .param("userId", userId)
        .param("courseId", courseId)
        .param("taskId", taskId)
        .param("title", title)
        .param("startsAt", startsAt)
        .param("endsAt", endsAt)
        .param("plannedMinutes", plannedMinutes)
        .update();
    return findSession(userId, id)
        .orElseThrow(() -> new IllegalStateException("Created study session was not found"));
  }

  public Optional<StudySession> updateSession(
      UUID userId,
      UUID sessionId,
      UUID courseId,
      UUID taskId,
      String title,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      int plannedMinutes,
      Integer actualMinutes,
      String status) {
    int updated =
        jdbc.sql(
                """
                update study_session
                set course_id = cast(:courseId as uuid),
                    task_id = cast(:taskId as uuid),
                    title = :title,
                    starts_at = :startsAt,
                    ends_at = cast(:endsAt as timestamptz),
                    planned_minutes = :plannedMinutes,
                    actual_minutes = cast(:actualMinutes as integer),
                    status = :status,
                    updated_at = clock_timestamp()
                where id = :sessionId and user_id = :userId
                """)
            .param("courseId", courseId)
            .param("taskId", taskId)
            .param("title", title)
            .param("startsAt", startsAt)
            .param("endsAt", endsAt)
            .param("plannedMinutes", plannedMinutes)
            .param("actualMinutes", actualMinutes)
            .param("status", status)
            .param("sessionId", sessionId)
            .param("userId", userId)
            .update();
    if (updated == 0) return Optional.empty();
    return findSession(userId, sessionId);
  }

  public boolean deleteSession(UUID userId, UUID sessionId) {
    return jdbc.sql("delete from study_session where id = :sessionId and user_id = :userId")
            .param("sessionId", sessionId)
            .param("userId", userId)
            .update()
        > 0;
  }

  public int goal(UUID userId) {
    return jdbc.sql("select weekly_minutes from study_goal where user_id = :userId")
        .param("userId", userId)
        .query(Integer.class)
        .optional()
        .orElse(300);
  }

  public void saveGoal(UUID userId, int weeklyMinutes) {
    jdbc.sql(
            """
            insert into study_goal (user_id, weekly_minutes)
            values (:userId, :weeklyMinutes)
            on conflict (user_id) do update
            set weekly_minutes = excluded.weekly_minutes,
                updated_at = clock_timestamp()
            """)
        .param("userId", userId)
        .param("weeklyMinutes", weeklyMinutes)
        .update();
  }

  private static Task mapTask(ResultSet rs) throws SQLException {
    return new Task(
        rs.getObject("id", UUID.class),
        rs.getObject("course_id", UUID.class),
        rs.getString("course_name"),
        rs.getString("title"),
        rs.getString("notes"),
        time(rs, "due_at"),
        rs.getString("priority"),
        rs.getString("status"),
        rs.getObject("estimated_minutes", Integer.class),
        time(rs, "created_at"),
        time(rs, "updated_at"));
  }

  private static StudySession mapSession(ResultSet rs) throws SQLException {
    return new StudySession(
        rs.getObject("id", UUID.class),
        rs.getObject("course_id", UUID.class),
        rs.getString("course_name"),
        rs.getObject("task_id", UUID.class),
        rs.getString("title"),
        time(rs, "starts_at"),
        time(rs, "ends_at"),
        rs.getInt("planned_minutes"),
        rs.getObject("actual_minutes", Integer.class),
        rs.getString("status"),
        time(rs, "created_at"),
        time(rs, "updated_at"));
  }

  private static OffsetDateTime time(ResultSet rs, String column) throws SQLException {
    return rs.getObject(column, OffsetDateTime.class);
  }
}
