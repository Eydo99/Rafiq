package com.example.rafiq.resources.persistence;

import com.example.rafiq.resources.api.WorkspaceResourceDtos.*;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class WorkspaceResourceQueries {
  public record EnrolledResourceTarget(UUID resourceId, String kind) {}

  private static final String COLUMNS =
      "r.id, r.kind, r.title, c.name as course_name, r.resource_url";
  private static final String ENROLLED =
      """
      from resource r
      join course c on c.id = r.course_id
      join student_course sc on sc.course_id = r.course_id and sc.user_id = :student
      """;
  private static final String PROGRESS =
      """
      left join user_resource_progress p on p.resource_id = r.id and p.user_id = :student
      """;
  private static final String FILTERS =
      """
      r.is_released
      and (cast(:courseId as uuid) is null or r.course_id = :courseId)
      and (cast(:kind as text) is null or r.kind = :kind)
      and strpos(lower(r.title), lower(:q)) > 0
      """;

  private final JdbcClient jdbc;

  public WorkspaceResourceQueries(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public List<Course> courses(UUID student) {
    return jdbc.sql(
            """
            select distinct c.id, c.name from course c
            join student_course sc on c.id = sc.course_id
            where sc.user_id = :student order by c.name, c.id
            """)
        .param("student", student)
        .query(Course.class)
        .list();
  }

  public List<Summary> list(
      UUID student, String query, String kind, UUID courseId, boolean limit) {
    String sql =
        "select "
            + COLUMNS
            + "\n"
            + ENROLLED
            + "where "
            + FILTERS
            + "order by lower(r.title), r.id"
            + (limit ? " limit 21" : "");
    return jdbc.sql(sql)
        .param("student", student)
        .param("q", query)
        .param("kind", kind)
        .param("courseId", courseId)
        .query((rs, row) -> summary(rs))
        .list();
  }

  public List<Assignment> assignments(
      UUID student, String query, String kind, UUID courseId, String status) {
    return jdbc.sql(
            "select "
                + COLUMNS
                + ", a.due_at, r.submission_url, p.submitted_at\n"
                + ENROLLED
                + "left join resource_assignment a on a.resource_id = r.id\n"
                + PROGRESS
                + "where "
                + FILTERS
                + """
                and r.kind in ('sheet', 'lab')
                and (
                  cast(:status as text) is null
                  or (:status = 'submitted' and p.submitted_at is not null)
                  or (:status = 'unsubmitted' and p.submitted_at is null)
                )
                order by a.due_at nulls last, r.title, r.id
                """)
        .param("student", student)
        .param("q", query)
        .param("kind", kind)
        .param("courseId", courseId)
        .param("status", status)
        .query(
            (rs, row) -> {
              Summary r = summary(rs);
              OffsetDateTime submittedAt = time(rs, "submitted_at");
              return new Assignment(
                  r.id(),
                  r.kind(),
                  r.title(),
                  r.courseName(),
                  time(rs, "due_at"),
                  r.resourceUrl(),
                  rs.getString("submission_url"),
                  submittedAt == null ? "unsubmitted" : "submitted",
                  submittedAt);
            })
        .list();
  }

  public List<Resume> continuing(UUID student, UUID courseId, String scope) {
    return jdbc.sql(
            "select "
                + COLUMNS
                + ", p.current_page, p.total_pages, p.current_problem, p.total_problems\n"
                + ENROLLED
                + PROGRESS
                + """
                where r.is_released
                  and r.kind in ('lecture', 'sheet', 'lab')
                  and (p.current_problem is not null or p.current_page is not null)
                  and not coalesce(p.is_finished, false)
                  and p.submitted_at is null
                  and (cast(:courseId as uuid) is null or r.course_id = :courseId)
                  and (
                    :scope = 'mine'
                    or r.owner_user_id is null
                    or r.owner_user_id = :student
                  )
                order by p.updated_at desc, r.id limit 2
                """)
        .param("student", student)
        .param("courseId", courseId)
        .param("scope", scope)
        .query((rs, row) -> mapResume(rs))
        .list();
  }

  public List<Deadline> dueSoon(UUID student, UUID courseId, String scope) {
    return jdbc.sql(
            "select "
                + COLUMNS
                + ", a.due_at, (a.due_at < now()) as is_overdue\n"
                + ENROLLED
                + "join resource_assignment a on a.resource_id = r.id\n"
                + PROGRESS
                + """
                where r.is_released
                  and r.kind in ('sheet', 'lab')
                  and a.due_at is not null
                  and p.submitted_at is null
                  and not coalesce(p.is_finished, false)
                  and (cast(:courseId as uuid) is null or r.course_id = :courseId)
                  and (
                    (:scope = 'class' and r.owner_user_id is null)
                    or (:scope = 'mine' and (
                      r.owner_user_id = :student
                      or p.resource_id is not null
                      or exists (
                        select 1 from resource_bookmark b
                        where b.user_id = :student and b.resource_id = r.id
                      )
                    ))
                  )
                order by a.due_at asc, r.id limit 5
                """)
        .param("student", student)
        .param("courseId", courseId)
        .param("scope", scope)
        .query((rs, row) -> new Deadline(summary(rs), time(rs, "due_at"), rs.getBoolean("is_overdue")))
        .list();
  }

  public List<CourseOverview> courseOverviews(UUID student, UUID courseId, String scope) {
    return jdbc.sql(
            """
            select
                c.id,
                c.code,
                c.name,
                coalesce(lec.opened_count, 0)::int as lectures_opened,
                coalesce(lec.total_count, 0)::int as lectures_total,
                coalesce(todo.todo_count, 0)::int as sheets_labs_todo,
                nxt.id as next_due_id,
                nxt.title as next_due_title,
                nxt.due_at as next_due_at
            from course c
            join student_course sc on sc.course_id = c.id and sc.user_id = :student
            left join lateral (
                select
                    count(*) filter (
                        where p.current_page is not null or coalesce(p.is_finished, false)
                    ) as opened_count,
                    count(*) as total_count
                from resource r
                left join user_resource_progress p
                    on p.resource_id = r.id and p.user_id = :student
                where r.course_id = c.id
                  and r.is_released
                  and r.kind = 'lecture'
                  and (
                    (:scope = 'class' and r.owner_user_id is null)
                    or (:scope = 'mine' and (
                      r.owner_user_id = :student
                      or p.resource_id is not null
                      or exists (
                        select 1 from resource_bookmark b
                        where b.user_id = :student and b.resource_id = r.id
                      )
                    ))
                  )
            ) lec on true
            left join lateral (
                select count(*) as todo_count
                from resource r
                left join user_resource_progress p
                    on p.resource_id = r.id and p.user_id = :student
                where r.course_id = c.id
                  and r.is_released
                  and r.kind in ('sheet', 'lab')
                  and p.submitted_at is null
                  and not coalesce(p.is_finished, false)
                  and (
                    (:scope = 'class' and r.owner_user_id is null)
                    or (:scope = 'mine' and (
                      r.owner_user_id = :student
                      or p.resource_id is not null
                      or exists (
                        select 1 from resource_bookmark b
                        where b.user_id = :student and b.resource_id = r.id
                      )
                    ))
                  )
            ) todo on true
            left join lateral (
                select r.id, r.title, a.due_at
                from resource r
                join resource_assignment a on a.resource_id = r.id
                left join user_resource_progress p
                    on p.resource_id = r.id and p.user_id = :student
                where r.course_id = c.id
                  and r.is_released
                  and r.kind in ('sheet', 'lab')
                  and p.submitted_at is null
                  and not coalesce(p.is_finished, false)
                  and a.due_at > now()
                  and (
                    (:scope = 'class' and r.owner_user_id is null)
                    or (:scope = 'mine' and (
                      r.owner_user_id = :student
                      or p.resource_id is not null
                      or exists (
                        select 1 from resource_bookmark b
                        where b.user_id = :student and b.resource_id = r.id
                      )
                    ))
                  )
                order by a.due_at asc, r.title asc, r.id asc
                limit 1
            ) nxt on true
            where (cast(:courseId as uuid) is null or c.id = :courseId)
            order by c.name, c.id
            """)
        .param("student", student)
        .param("courseId", courseId)
        .param("scope", scope)
        .query(
            (rs, row) -> {
              UUID nextDueId = rs.getObject("next_due_id", UUID.class);
              NextDue nextDue =
                  nextDueId == null
                      ? null
                      : new NextDue(
                          nextDueId, rs.getString("next_due_title"), time(rs, "next_due_at"));
              return new CourseOverview(
                  rs.getObject("id", UUID.class),
                  rs.getString("code"),
                  rs.getString("name"),
                  rs.getInt("lectures_opened"),
                  rs.getInt("lectures_total"),
                  rs.getInt("sheets_labs_todo"),
                  nextDue);
            })
        .list();
  }

  public List<Activity> activity(UUID student, UUID courseId, String scope) {
    return jdbc.sql(
            "select "
                + COLUMNS
                + ", r.created_at, r.updated_at\n"
                + ENROLLED
                + """
                where r.is_released
                  and (cast(:courseId as uuid) is null or r.course_id = :courseId)
                  and (
                    (:scope = 'class' and r.owner_user_id is null)
                    or (:scope = 'mine' and (
                      r.owner_user_id = :student
                      or exists (
                        select 1 from resource_bookmark b
                        where b.user_id = :student and b.resource_id = r.id
                      )
                      or exists (
                        select 1 from user_resource_progress p
                        where p.user_id = :student and p.resource_id = r.id
                      )
                    ))
                  )
                order by r.updated_at desc, r.id limit 5
                """)
        .param("student", student)
        .param("courseId", courseId)
        .param("scope", scope)
        .query(
            (rs, row) -> {
              Summary resource = summary(rs);
              OffsetDateTime changedAt = time(rs, "updated_at");
              String change = changedAt.isAfter(time(rs, "created_at")) ? "updated" : "new";
              return new Activity(resource.id() + ":" + change, resource, change, changedAt);
            })
        .list();
  }

  public OffsetDateTime lastClassUpdateAt(UUID student, UUID courseId) {
    return jdbc.sql(
            """
            select max(r.updated_at)
            from resource r
            join student_course sc on sc.course_id = r.course_id and sc.user_id = :student
            where r.is_released
              and r.owner_user_id is null
              and (cast(:courseId as uuid) is null or r.course_id = :courseId)
            """)
        .param("student", student)
        .param("courseId", courseId)
        .query((rs, row) -> time(rs, 1))
        .optional()
        .orElse(null);
  }

  public Optional<EnrolledResourceTarget> findEnrolledTrackableResource(
      UUID student, UUID resourceId) {
    return jdbc.sql(
            """
            select r.id as resource_id, r.kind
            from resource r
            join student_course sc on sc.course_id = r.course_id and sc.user_id = :student
            where r.id = :resourceId
              and r.is_released
              and r.kind in ('lecture', 'sheet', 'lab')
            """)
        .param("student", student)
        .param("resourceId", resourceId)
        .query(
            (rs, row) ->
                new EnrolledResourceTarget(
                    rs.getObject("resource_id", UUID.class), rs.getString("kind")))
        .optional();
  }

  public Optional<Resume> upsertProgress(
      UUID student,
      UUID resourceId,
      Integer currentPage,
      Integer totalPages,
      Integer currentProblem,
      Integer totalProblems,
      Boolean finished) {
    jdbc.sql(
            """
            insert into user_resource_progress (
                user_id, resource_id, current_page, total_pages, current_problem, total_problems, is_finished, updated_at
            ) values (
                :student, :resourceId, :currentPage, :totalPages, :currentProblem, :totalProblems, coalesce(:finished, false), clock_timestamp()
            )
            on conflict (user_id, resource_id) do update set
                current_page = coalesce(:currentPage, user_resource_progress.current_page),
                total_pages = coalesce(:totalPages, user_resource_progress.total_pages),
                current_problem = coalesce(:currentProblem, user_resource_progress.current_problem),
                total_problems = coalesce(:totalProblems, user_resource_progress.total_problems),
                is_finished = coalesce(:finished, user_resource_progress.is_finished),
                updated_at = clock_timestamp()
            """)
        .param("student", student)
        .param("resourceId", resourceId)
        .param("currentPage", currentPage)
        .param("totalPages", totalPages)
        .param("currentProblem", currentProblem)
        .param("totalProblems", totalProblems)
        .param("finished", finished)
        .update();

    return jdbc.sql(
            "select "
                + COLUMNS
                + ", p.current_page, p.total_pages, p.current_problem, p.total_problems\n"
                + ENROLLED
                + PROGRESS
                + """
                where r.id = :resourceId
                  and (p.current_problem is not null or p.current_page is not null)
                """)
        .param("student", student)
        .param("resourceId", resourceId)
        .query((rs, row) -> mapResume(rs))
        .optional();
  }

  private static Resume mapResume(ResultSet rs) throws SQLException {
    Summary resource = summary(rs);
    Integer currentProblem = (Integer) rs.getObject("current_problem");
    Integer totalProblems = (Integer) rs.getObject("total_problems");
    Integer currentPage = (Integer) rs.getObject("current_page");
    Integer totalPages = (Integer) rs.getObject("total_pages");

    if (currentProblem != null) {
      Integer pct = percent(currentProblem, totalProblems);
      return new Resume(resource, new PagePosition("problem", currentProblem, totalProblems), pct);
    }
    int page = currentPage == null ? 1 : currentPage;
    Integer pct = percent(page, totalPages);
    return new Resume(resource, new PagePosition("page", page, totalPages), pct);
  }

  private static Integer percent(int current, Integer total) {
    if (total == null || total <= 0) {
      return null;
    }
    return Math.min(100, Math.max(0, Math.round(current * 100f / total)));
  }

  static Summary summary(ResultSet rs) throws SQLException {
    return new Summary(
        rs.getObject("id", UUID.class),
        rs.getString("kind"),
        rs.getString("title"),
        rs.getString("course_name"),
        rs.getString("resource_url"));
  }

  private static OffsetDateTime time(ResultSet rs, String column) throws SQLException {
    return rs.getObject(column, OffsetDateTime.class);
  }

  private static OffsetDateTime time(ResultSet rs, int index) throws SQLException {
    return rs.getObject(index, OffsetDateTime.class);
  }
}
