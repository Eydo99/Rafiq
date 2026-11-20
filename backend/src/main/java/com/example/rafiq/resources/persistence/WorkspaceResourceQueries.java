package com.example.rafiq.resources.persistence;

import com.example.rafiq.resources.api.WorkspaceResourceDtos.*;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class WorkspaceResourceQueries {
  private static final String COLUMNS = "r.id, r.kind, r.title, c.name as course_name, r.resource_url";
  private static final String ENROLLED = """
      from resource r
      join course c on c.id = r.course_id
      join student_course sc on sc.course_id = r.course_id and sc.user_id = :student
      """;
  private static final String PROGRESS = """
      left join user_resource_progress p on p.resource_id = r.id and p.user_id = :student
      """;
  private static final String FILTERS = """
      (cast(:courseId as uuid) is null or r.course_id = :courseId)
      and (cast(:kind as text) is null or r.kind = :kind)
      and strpos(lower(r.title), lower(:q)) > 0
      """;

  private final JdbcClient jdbc;

  public WorkspaceResourceQueries(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public List<Course> courses(UUID student) {
    return jdbc.sql("""
        select c.id, c.name from course c
        join student_course sc on c.id = sc.course_id
        where sc.user_id = :student order by c.name, c.id
        """).param("student", student).query(Course.class).list();
  }

  public List<Summary> list(UUID student, String query, String kind, UUID courseId, boolean limit) {
    String sql = "select " + COLUMNS + "\n" + ENROLLED + "where " + FILTERS
        + "order by lower(r.title), r.id" + (limit ? " limit 21" : "");
    return jdbc.sql(sql).param("student", student).param("q", query)
        .param("kind", kind).param("courseId", courseId)
        .query((rs, row) -> summary(rs)).list();
  }

  public List<Assignment> assignments(UUID student, String query, String kind, UUID courseId, String status) {
    return jdbc.sql("select " + COLUMNS + ", a.due_at, r.submission_url, p.submitted_at\n"
        + ENROLLED + "left join resource_assignment a on a.resource_id = r.id\n" + PROGRESS
        + "where " + FILTERS + """
        and r.kind in ('sheet', 'lab')
        and (
          cast(:status as text) is null
          or (:status = 'submitted' and p.submitted_at is not null)
          or (:status = 'unsubmitted' and p.submitted_at is null)
        )
        order by a.due_at nulls last, r.title, r.id
        """).param("student", student).param("q", query).param("kind", kind)
        .param("courseId", courseId).param("status", status)
        .query((rs, row) -> {
          Summary r = summary(rs);
          OffsetDateTime submittedAt = time(rs, "submitted_at");
          return new Assignment(r.id(), r.kind(), r.title(), r.courseName(), time(rs, "due_at"),
              r.resourceUrl(), rs.getString("submission_url"),
              submittedAt == null ? "unsubmitted" : "submitted", submittedAt);
        }).list();
  }

  public List<Resume> continuing(UUID student) {
    return jdbc.sql("select " + COLUMNS + ", p.current_page\n" + ENROLLED + PROGRESS + """
        where r.kind = 'lecture' and p.current_page is not null and not p.is_finished
        order by p.updated_at desc, r.id limit 2
        """).param("student", student)
        .query((rs, row) -> new Resume(summary(rs), new PagePosition("page", rs.getInt("current_page"), null), null))
        .list();
  }

  public List<Deadline> dueSoon(UUID student) {
    return jdbc.sql("select " + COLUMNS + ", a.due_at\n" + ENROLLED
        + "join resource_assignment a on a.resource_id = r.id\n" + PROGRESS + """
        where a.due_at >= now() and a.due_at < now() + interval '7 days'
          and p.submitted_at is null
        order by a.due_at, r.id limit 4
        """).param("student", student)
        .query((rs, row) -> new Deadline(summary(rs), time(rs, "due_at"))).list();
  }

  public List<Activity> activity(UUID student) {
    return jdbc.sql("select " + COLUMNS + ", r.created_at, r.updated_at\n" + ENROLLED + """
        order by r.updated_at desc, r.id limit 5
        """).param("student", student).query((rs, row) -> {
          Summary resource = summary(rs);
          OffsetDateTime changedAt = time(rs, "updated_at");
          String change = changedAt.isAfter(time(rs, "created_at")) ? "updated" : "new";
          return new Activity(resource.id() + ":" + change, resource, change, changedAt);
        }).list();
  }

  static Summary summary(ResultSet rs) throws SQLException {
    return new Summary(rs.getObject("id", UUID.class), rs.getString("kind"), rs.getString("title"),
        rs.getString("course_name"), rs.getString("resource_url"));
  }

  private static OffsetDateTime time(ResultSet rs, String column) throws SQLException {
    return rs.getObject(column, OffsetDateTime.class);
  }
}
