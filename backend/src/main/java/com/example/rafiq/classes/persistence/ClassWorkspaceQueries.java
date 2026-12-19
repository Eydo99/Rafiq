package com.example.rafiq.classes.persistence;

import com.example.rafiq.classes.api.ClassWorkspaceDtos.*;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ClassWorkspaceQueries {

  private static final String COURSE_SELECT = """
      select
          c.id,
          c.name,
          c.code,
          c.academic_level,
          c.bylaws_year,
          c.semester,
          c.academic_year,
          c.status,
          c.description,
          c.lecturer_name,
          c.teaching_assistants,
          c.created_at,
          sc.group_number,
          sc.is_pinned,
          (select count(*) from resource r where r.course_id = c.id) as resource_count,
          la.id as ann_id,
          la.title as ann_title,
          la.body as ann_body,
          la.is_important as ann_important,
          la.created_at as ann_created_at,
          lr.id as res_id,
          lr.kind as res_kind,
          lr.title as res_title,
          lr.created_at as res_created_at,
          lr.updated_at as res_updated_at,
          nd.id as dl_id,
          nd.kind as dl_kind,
          nd.title as dl_title,
          nd.due_at as dl_due_at,
          nd.resource_url as dl_resource_url,
          nd.submission_url as dl_submission_url,
          nd.submitted_at as dl_submitted_at
      from course c
      join student_course sc on sc.course_id = c.id
      left join lateral (
          select a.id, a.title, a.body, a.is_important, a.created_at
          from course_announcement a
          where a.course_id = c.id
          order by a.is_important desc, a.created_at desc, a.id
          limit 1
      ) la on true
      left join lateral (
          select r.id, r.kind, r.title, r.created_at, r.updated_at
          from resource r
          where r.course_id = c.id
          order by r.updated_at desc, r.id
          limit 1
      ) lr on true
      left join lateral (
          select r.id, r.kind, r.title, ra.due_at, r.resource_url, r.submission_url, p.submitted_at
          from resource r
          join resource_assignment ra on ra.resource_id = r.id
          left join user_resource_progress p on p.resource_id = r.id and p.user_id = :student
          where r.course_id = c.id
            and ra.due_at >= now()
            and p.submitted_at is null
          order by ra.due_at asc, r.id
          limit 1
      ) nd on true
      where sc.user_id = :student
      """;

  private final JdbcClient jdbc;

  public ClassWorkspaceQueries(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public record CourseRecord(ClassCard card, OffsetDateTime createdAt) {}

  public List<ClassCard> enrolledCourses(UUID student) {
    return jdbc.sql(COURSE_SELECT + "\norder by sc.is_pinned desc, lower(c.name), c.id")
        .param("student", student)
        .query((rs, row) -> mapCourseRecord(rs).card())
        .list();
  }

  public Optional<CourseRecord> enrolledCourse(UUID student, UUID courseId) {
    return jdbc.sql(COURSE_SELECT + "\nand c.id = :courseId")
        .param("student", student)
        .param("courseId", courseId)
        .query((rs, row) -> mapCourseRecord(rs))
        .optional();
  }

  public List<ClassAdmin> admins(UUID courseId) {
    return jdbc.sql("""
        select u.id as user_id, u.username, ca.role_label
        from course_admin ca
        join app_user u on u.id = ca.user_id
        where ca.course_id = :courseId
        order by lower(u.username), u.id
        """)
        .param("courseId", courseId)
        .query(
            (rs, row) ->
                new ClassAdmin(
                    rs.getObject("user_id", UUID.class),
                    rs.getString("username"),
                    rs.getString("role_label")))
        .list();
  }

  public List<ClassAnnouncement> announcements(UUID courseId) {
    return jdbc.sql("""
        select a.id, a.title, a.body, a.is_important, u.username as author_name, a.created_at
        from course_announcement a
        left join app_user u on u.id = a.author_id
        where a.course_id = :courseId
        order by a.is_important desc, a.created_at desc, a.id
        limit 20
        """)
        .param("courseId", courseId)
        .query(
            (rs, row) ->
                new ClassAnnouncement(
                    rs.getObject("id", UUID.class),
                    rs.getString("title"),
                    rs.getString("body"),
                    rs.getBoolean("is_important"),
                    rs.getString("author_name"),
                    time(rs, "created_at")))
        .list();
  }

  public List<ClassActivity> recentActivity(UUID courseId) {
    return jdbc.sql("""
        select r.id, r.kind, r.title, r.resource_url, r.created_at, r.updated_at
        from resource r
        where r.course_id = :courseId
        order by r.updated_at desc, r.id
        limit 8
        """)
        .param("courseId", courseId)
        .query(
            (rs, row) -> {
              UUID resourceId = rs.getObject("id", UUID.class);
              OffsetDateTime createdAt = time(rs, "created_at");
              OffsetDateTime updatedAt = time(rs, "updated_at");
              String change = updatedAt.isAfter(createdAt) ? "updated" : "new";
              return new ClassActivity(
                  resourceId + ":" + change,
                  resourceId,
                  rs.getString("kind"),
                  rs.getString("title"),
                  change,
                  rs.getString("resource_url"),
                  updatedAt);
            })
        .list();
  }

  public List<UpcomingEvent> upcomingEvents(UUID student, UUID courseId) {
    return jdbc.sql("""
        select r.id, r.kind, r.title, ra.due_at, r.resource_url, r.submission_url, p.submitted_at
        from resource r
        join resource_assignment ra on ra.resource_id = r.id
        left join user_resource_progress p on p.resource_id = r.id and p.user_id = :student
        where r.course_id = :courseId
          and ra.due_at >= now()
        order by ra.due_at asc, r.id
        limit 6
        """)
        .param("student", student)
        .param("courseId", courseId)
        .query(
            (rs, row) -> {
              OffsetDateTime submittedAt = time(rs, "submitted_at");
              return new UpcomingEvent(
                  rs.getObject("id", UUID.class),
                  rs.getString("kind"),
                  rs.getString("title"),
                  time(rs, "due_at"),
                  rs.getString("resource_url"),
                  rs.getString("submission_url"),
                  submittedAt == null ? "unsubmitted" : "submitted");
            })
        .list();
  }

  public boolean setPinned(UUID student, UUID courseId, boolean pinned) {
    return jdbc.sql("""
            update student_course
            set is_pinned = :pinned
            where user_id = :student and course_id = :courseId
            """)
            .param("pinned", pinned)
            .param("student", student)
            .param("courseId", courseId)
            .update()
        > 0;
  }

  public List<CourseCatalogItem> courseCatalog(UUID student) {
    return jdbc.sql("""
        select
            c.id,
            c.name,
            c.code,
            c.academic_level,
            c.bylaws_year,
            c.semester,
            c.academic_year,
            c.status,
            c.description,
            c.lecturer_name,
            c.teaching_assistants,
            (select count(*) from resource r where r.course_id = c.id) as resource_count,
            (sc.user_id is not null) as is_enrolled,
            req.id as req_id,
            req.status as req_status,
            req.created_at as req_created_at,
            req.rejection_reason as req_rejection_reason
        from course c
        left join student_course sc on sc.course_id = c.id and sc.user_id = :student
        left join lateral (
            select r.id, r.status, r.created_at, r.rejection_reason
            from course_enrollment_request r
            where r.course_id = c.id and r.user_id = :student
            order by r.created_at desc, r.id desc
            limit 1
        ) req on true
        where c.status <> 'archived'
        order by (sc.user_id is not null) asc, lower(c.name), c.id
        """)
        .param("student", student)
        .query(
            (rs, row) -> {
              boolean isEnrolled = rs.getBoolean("is_enrolled");
              String reqStatus = rs.getString("req_status");
              String enrollmentStatus =
                  isEnrolled ? "enrolled" : (reqStatus != null ? reqStatus : "none");
              return new CourseCatalogItem(
                  rs.getObject("id", UUID.class),
                  rs.getString("name"),
                  rs.getString("code"),
                  rs.getObject("academic_level", Short.class),
                  rs.getObject("bylaws_year", Short.class),
                  rs.getString("semester"),
                  rs.getString("academic_year"),
                  rs.getString("status"),
                  rs.getString("description"),
                  rs.getString("lecturer_name"),
                  parseTeachingAssistants(rs.getString("teaching_assistants")),
                  rs.getInt("resource_count"),
                  enrollmentStatus,
                  rs.getObject("req_id", UUID.class),
                  time(rs, "req_created_at"),
                  rs.getString("req_rejection_reason"));
            })
        .list();
  }

  public record CourseTarget(UUID id, String name, String code, String status) {}

  public Optional<CourseTarget> findCourseTarget(UUID courseId) {
    return jdbc.sql("select id, name, code, status from course where id = :courseId")
        .param("courseId", courseId)
        .query(
            (rs, row) ->
                new CourseTarget(
                    rs.getObject("id", UUID.class),
                    rs.getString("name"),
                    rs.getString("code"),
                    rs.getString("status")))
        .optional();
  }

  public boolean isEnrolled(UUID student, UUID courseId) {
    return Boolean.TRUE.equals(
        jdbc.sql(
                "select exists (select 1 from student_course where user_id = :student and course_id = :courseId)")
            .param("student", student)
            .param("courseId", courseId)
            .query(Boolean.class)
            .single());
  }

  public boolean hasPendingEnrollmentRequest(UUID student, UUID courseId) {
    return Boolean.TRUE.equals(
        jdbc.sql(
                """
                select exists (
                    select 1 from course_enrollment_request
                    where user_id = :student and course_id = :courseId and status = 'pending'
                )
                """)
            .param("student", student)
            .param("courseId", courseId)
            .query(Boolean.class)
            .single());
  }

  public EnrollmentRequestItem createEnrollmentRequest(
      UUID student, CourseTarget course, String note) {
    UUID requestId = UUID.randomUUID();
    OffsetDateTime createdAt =
        jdbc.sql(
                """
                insert into course_enrollment_request (id, course_id, user_id, status, note)
                values (:id, :courseId, :userId, 'pending', :note)
                returning created_at
                """)
            .param("id", requestId)
            .param("courseId", course.id())
            .param("userId", student)
            .param("note", note)
            .query((rs, row) -> time(rs, "created_at"))
            .single();
    return new EnrollmentRequestItem(
        requestId, course.id(), course.name(), course.code(), "pending", note, null, createdAt);
  }

  public boolean cancelPendingEnrollmentRequest(UUID student, UUID requestId) {
    return jdbc.sql("""
            delete from course_enrollment_request
            where id = :requestId and user_id = :student and status = 'pending'
            """)
            .param("requestId", requestId)
            .param("student", student)
            .update()
        > 0;
  }

  public boolean canManageAnyCourse(UUID userId) {
    return Boolean.TRUE.equals(
        jdbc.sql("""
                select exists (
                    select 1
                    from course c
                    join class_leader cl on cl.class_id = c.class_id
                    where cl.user_id = :userId and cl.role = 'LEADER'
                ) or exists (
                    select 1 from student_course sc
                    where sc.user_id = :userId
                      and sc.class_role = 'LEADER'
                )
                """)
            .param("userId", userId)
            .query(Boolean.class)
            .single());
  }

  public boolean canManageAnyCourse(UUID userId, Set<String> roleCodes) {
    return roleCodes != null && roleCodes.contains("ADMIN") || canManageAnyCourse(userId);
  }

  public boolean canManageCourse(UUID userId, UUID courseId) {
    return Boolean.TRUE.equals(
        jdbc.sql("""
                select exists (
                    select 1 from course_admin where course_id = :courseId and user_id = :userId
                ) or exists (
                    select 1
                    from course c
                    join class_leader cl on cl.class_id = c.class_id
                    where c.id = :courseId and cl.user_id = :userId
                ) or exists (
                    select 1 from student_course sc
                    where sc.course_id = :courseId
                      and sc.user_id = :userId
                      and sc.class_role in ('LEADER', 'CO_LEADER', 'MODERATOR')
                )
                """)
            .param("courseId", courseId)
            .param("userId", userId)
            .query(Boolean.class)
            .single());
  }

  public boolean canManageCourse(UUID userId, Set<String> roleCodes, UUID courseId) {
    return roleCodes != null && roleCodes.contains("ADMIN") || canManageCourse(userId, courseId);
  }

  public boolean isClassLeader(UUID userId, UUID courseId) {
    return Boolean.TRUE.equals(
        jdbc.sql("""
                select exists (
                    select 1
                    from course c
                    join class_leader cl on cl.class_id = c.class_id
                    where c.id = :courseId and cl.user_id = :userId and cl.role = 'LEADER'
                ) or exists (
                    select 1 from student_course
                    where user_id = :userId and course_id = :courseId and class_role = 'LEADER'
                )
                """)
            .param("userId", userId)
            .param("courseId", courseId)
            .query(Boolean.class)
            .single());
  }

  public boolean courseExists(UUID courseId) {
    return Boolean.TRUE.equals(jdbc.sql("select exists (select 1 from course where id = :courseId)")
        .param("courseId", courseId).query(Boolean.class).single());
  }

  public boolean userExists(UUID userId) {
    return Boolean.TRUE.equals(jdbc.sql("select exists (select 1 from app_user where id = :userId)")
        .param("userId", userId).query(Boolean.class).single());
  }

  public Optional<String> classMemberRole(UUID courseId, UUID userId) {
    return jdbc.sql("""
        select coalesce(class_role, 'STUDENT') from student_course
        where course_id = :courseId and user_id = :userId
        """)
        .param("courseId", courseId)
        .param("userId", userId)
        .query(String.class)
        .optional();
  }

  public List<ClassMember> classMembers(UUID courseId) {
    return jdbc.sql("""
        select u.id, u.username, coalesce(sc.class_role, 'STUDENT') as class_role
        from student_course sc
        join app_user u on u.id = sc.user_id
        where sc.course_id = :courseId
        order by case sc.class_role when 'LEADER' then 0 when 'MODERATOR' then 1 else 2 end,
                 lower(u.username), u.id
        """)
        .param("courseId", courseId)
        .query((rs, row) -> new ClassMember(
            rs.getObject("id", UUID.class), rs.getString("username"), rs.getString("class_role")))
        .list();
  }

  public List<ClassMember> searchAvailableStudents(UUID courseId, String query) {
    return jdbc.sql("""
        select u.id, u.username, 'STUDENT' as class_role
        from app_user u
        where lower(u.username) like :query
          and not exists (
              select 1 from student_course sc where sc.course_id = :courseId and sc.user_id = u.id
          )
        order by lower(u.username), u.id
        limit 20
        """)
        .param("courseId", courseId)
        .param("query", "%" + query.strip().toLowerCase() + "%")
        .query((rs, row) -> new ClassMember(
            rs.getObject("id", UUID.class), rs.getString("username"), rs.getString("class_role")))
        .list();
  }

  public boolean addClassMember(UUID courseId, UUID userId) {
    return jdbc.sql("""
        insert into student_course (user_id, course_id, class_role)
        values (:userId, :courseId, 'STUDENT')
        on conflict (user_id, course_id) do nothing
        """)
        .param("courseId", courseId)
        .param("userId", userId)
        .update() > 0;
  }

  public boolean removeClassStudent(UUID courseId, UUID userId) {
    return jdbc.sql("""
        delete from student_course
        where course_id = :courseId and user_id = :userId and coalesce(class_role, 'STUDENT') = 'STUDENT'
        """)
        .param("courseId", courseId)
        .param("userId", userId)
        .update() > 0;
  }

  public boolean makeClassModerator(UUID courseId, UUID userId) {
    int updated = jdbc.sql("""
        update student_course set class_role = 'MODERATOR'
        where course_id = :courseId and user_id = :userId
          and coalesce(class_role, 'STUDENT') = 'STUDENT'
        """)
        .param("courseId", courseId)
        .param("userId", userId)
        .update();
    if (updated > 0) {
      jdbc.sql("""
          insert into course_admin (course_id, user_id, role_label)
          values (:courseId, :userId, 'Moderator')
          on conflict (course_id, user_id) do update set role_label = excluded.role_label
          """)
          .param("courseId", courseId)
          .param("userId", userId)
          .update();
    }
    return updated > 0;
  }

  public boolean makeClassStudent(UUID courseId, UUID userId) {
    int updated = jdbc.sql("""
        update student_course set class_role = 'STUDENT'
        where course_id = :courseId and user_id = :userId and class_role = 'MODERATOR'
        """)
        .param("courseId", courseId)
        .param("userId", userId)
        .update();
    if (updated > 0) {
      jdbc.sql("""
          delete from course_admin
          where course_id = :courseId and user_id = :userId and role_label = 'Moderator'
          """)
          .param("courseId", courseId)
          .param("userId", userId)
          .update();
    }
    return updated > 0;
  }

  public List<PendingEnrollmentRequest> pendingEnrollmentRequests(
      UUID userId, UUID courseId) {
    return jdbc.sql("""
        select
            r.id,
            r.course_id,
            c.name as course_name,
            c.code as course_code,
            r.user_id,
            u.username,
            r.status,
            r.note,
            r.created_at
        from course_enrollment_request r
        join course c on c.id = r.course_id
        join app_user u on u.id = r.user_id
        where r.status = 'pending'
          and (cast(:courseId as uuid) is null or r.course_id = :courseId)
          and (
            exists (
                select 1 from student_course sc
                where sc.course_id = r.course_id
                  and sc.user_id = :userId
                  and sc.class_role = 'LEADER'
            )
            or exists (
                select 1
                from course c
                join class_leader cl on cl.class_id = c.class_id
                where c.id = r.course_id
                  and cl.user_id = :userId
                  and cl.role = 'LEADER'
            )
          )
        order by r.created_at asc, r.id asc
        """)
        .param("courseId", courseId)
        .param("userId", userId)
        .query(
            (rs, row) ->
                new PendingEnrollmentRequest(
                    rs.getObject("id", UUID.class),
                    rs.getObject("course_id", UUID.class),
                    rs.getString("course_name"),
                    rs.getString("course_code"),
                    rs.getObject("user_id", UUID.class),
                    rs.getString("username"),
                    rs.getString("status"),
                    rs.getString("note"),
                    time(rs, "created_at")))
        .list();
  }

  public Optional<PendingEnrollmentRequest> findEnrollmentRequest(UUID requestId) {
    return jdbc.sql("""
        select
            r.id,
            r.course_id,
            c.name as course_name,
            c.code as course_code,
            r.user_id,
            u.username,
            r.status,
            r.note,
            r.created_at
        from course_enrollment_request r
        join course c on c.id = r.course_id
        join app_user u on u.id = r.user_id
        where r.id = :requestId
        """)
        .param("requestId", requestId)
        .query(
            (rs, row) ->
                new PendingEnrollmentRequest(
                    rs.getObject("id", UUID.class),
                    rs.getObject("course_id", UUID.class),
                    rs.getString("course_name"),
                    rs.getString("course_code"),
                    rs.getObject("user_id", UUID.class),
                    rs.getString("username"),
                    rs.getString("status"),
                    rs.getString("note"),
                    time(rs, "created_at")))
        .optional();
  }

  public boolean markEnrollmentRequestReviewed(
      UUID requestId, UUID reviewerId, String decision, String rejectionReason) {
    return jdbc.sql("""
            update course_enrollment_request
            set status = :decision,
                reviewed_by = :reviewerId,
                reviewed_at = now(),
                rejection_reason = :rejectionReason,
                updated_at = now()
            where id = :requestId and status = 'pending'
            """)
            .param("decision", decision)
            .param("reviewerId", reviewerId)
            .param("rejectionReason", rejectionReason)
            .param("requestId", requestId)
            .update()
        > 0;
  }

  public void enrollStudent(UUID userId, UUID courseId) {
    jdbc.sql("""
        insert into student_course (user_id, course_id)
        values (:userId, :courseId)
        on conflict (user_id, course_id) do nothing
        """)
        .param("userId", userId)
        .param("courseId", courseId)
        .update();
  }

  public static List<String> parseTeachingAssistants(String raw) {
    if (raw == null || raw.isBlank()) return List.of();
    String trimmed = raw.strip();
    if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
      String inner = trimmed.substring(1, trimmed.length() - 1).trim();
      if (inner.isEmpty()) return List.of();
      List<String> items = new ArrayList<>();
      for (String part : inner.split(",")) {
        String cleaned = part.strip();
        if (cleaned.length() >= 2
            && ((cleaned.startsWith("\"") && cleaned.endsWith("\""))
                || (cleaned.startsWith("'") && cleaned.endsWith("'")))) {
          cleaned = cleaned.substring(1, cleaned.length() - 1).strip();
        }
        if (!cleaned.isEmpty()) items.add(cleaned);
      }
      return List.copyOf(items);
    }
    return Arrays.stream(trimmed.split("[,;\\r\\n]+"))
        .map(String::strip)
        .filter(s -> !s.isEmpty())
        .toList();
  }

  private static CourseRecord mapCourseRecord(ResultSet rs) throws SQLException {
    ClassUpdate annUpdate = null;
    UUID annId = rs.getObject("ann_id", UUID.class);
    if (annId != null) {
      annUpdate =
          new ClassUpdate(
              "announcement:" + annId,
              "announcement",
              rs.getString("ann_title"),
              rs.getString("ann_body"),
              rs.getBoolean("ann_important"),
              time(rs, "ann_created_at"));
    }

    ClassUpdate resUpdate = null;
    UUID resId = rs.getObject("res_id", UUID.class);
    if (resId != null) {
      OffsetDateTime resCreatedAt = time(rs, "res_created_at");
      OffsetDateTime resUpdatedAt = time(rs, "res_updated_at");
      String change = resUpdatedAt.isAfter(resCreatedAt) ? "updated" : "new";
      resUpdate =
          new ClassUpdate(
              "resource:" + resId + ":" + change,
              "resource",
              rs.getString("res_title"),
              rs.getString("res_kind") + ":" + change,
              false,
              resUpdatedAt);
    }

    ClassUpdate latestUpdate = pickLatestUpdate(annUpdate, resUpdate);

    UpcomingEvent nextDeadline = null;
    UUID dlId = rs.getObject("dl_id", UUID.class);
    if (dlId != null) {
      OffsetDateTime dlSubmittedAt = time(rs, "dl_submitted_at");
      nextDeadline =
          new UpcomingEvent(
              dlId,
              rs.getString("dl_kind"),
              rs.getString("dl_title"),
              time(rs, "dl_due_at"),
              rs.getString("dl_resource_url"),
              rs.getString("dl_submission_url"),
              dlSubmittedAt == null ? "unsubmitted" : "submitted");
    }

    ClassCard card =
        new ClassCard(
            rs.getObject("id", UUID.class),
            rs.getString("name"),
            rs.getString("code"),
            rs.getObject("academic_level", Short.class),
            rs.getObject("bylaws_year", Short.class),
            rs.getString("semester"),
            rs.getString("academic_year"),
            rs.getString("status"),
            rs.getString("description"),
            rs.getString("lecturer_name"),
            parseTeachingAssistants(rs.getString("teaching_assistants")),
            rs.getObject("group_number", Short.class),
            rs.getBoolean("is_pinned"),
            rs.getInt("resource_count"),
            latestUpdate,
            nextDeadline);
    return new CourseRecord(card, time(rs, "created_at"));
  }

  private static ClassUpdate pickLatestUpdate(ClassUpdate announcement, ClassUpdate resource) {
    if (announcement == null) return resource;
    if (resource == null) return announcement;
    if (announcement.isImportant() && !announcement.occurredAt().isBefore(resource.occurredAt())) {
      return announcement;
    }
    return announcement.occurredAt().isAfter(resource.occurredAt()) ? announcement : resource;
  }

  private static OffsetDateTime time(ResultSet rs, String column) throws SQLException {
    return rs.getObject(column, OffsetDateTime.class);
  }
}
