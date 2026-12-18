package com.example.rafiq.admin.persistence;

import com.example.rafiq.admin.api.AdminDtos.*;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AdminQueries {
  private final JdbcClient jdbc;

  public AdminQueries(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public OverviewMetrics overviewMetrics() {
    return jdbc.sql(
            """
            select
                (select count(*) from app_user)::int as total_users,
                (select count(distinct user_id) from app_user_role where role_code = 'ADMIN')::int as admin_count,
                (select count(*) from user_totp_factor where status = 'ACTIVE')::int as mfa_enabled_users,
                (select count(*) from course)::int as total_courses,
                (select count(*) from course where status = 'active')::int as active_courses,
                (select count(*) from course_enrollment_request where status = 'pending')::int as pending_enrollment_requests,
                (select count(*) from resource)::int as total_resources,
                (select count(*) from resource where not is_released)::int as unreleased_resources,
                (select count(*) from resource_file_cache)::int as cached_pdf_count,
                (select coalesce(sum(size_bytes), 0) from resource_file_cache)::bigint as cached_pdf_bytes,
                (select count(*) from chat_reports where status = 'OPEN')::int as open_chat_reports,
                (select count(*) from chat_mutes where lifted_at is null and (expires_at is null or expires_at > now()))::int as active_chat_mutes,
                (select count(*) from chat_rooms where is_locked)::int as locked_chat_rooms,
                (select coalesce(sum(coalesce(actual_minutes, planned_minutes)), 0)
                 from study_session
                 where status = 'completed' and starts_at >= now() - interval '7 days')::int as study_minutes_7d
            """)
        .query(
            (rs, row) ->
                new OverviewMetrics(
                    rs.getInt("total_users"),
                    rs.getInt("admin_count"),
                    rs.getInt("mfa_enabled_users"),
                    rs.getInt("total_courses"),
                    rs.getInt("active_courses"),
                    rs.getInt("pending_enrollment_requests"),
                    rs.getInt("total_resources"),
                    rs.getInt("unreleased_resources"),
                    rs.getInt("cached_pdf_count"),
                    rs.getLong("cached_pdf_bytes"),
                    rs.getInt("open_chat_reports"),
                    rs.getInt("active_chat_mutes"),
                    rs.getInt("locked_chat_rooms"),
                    rs.getInt("study_minutes_7d")))
        .single();
  }

  public List<AdminUserItem> listUsers(String search, String role, int limit) {
    String like = search == null || search.isBlank() ? null : "%" + search.strip().toLowerCase() + "%";
    String roleFilter = role == null || role.isBlank() ? null : role.strip().toUpperCase();
    return jdbc.sql(
            """
            select
                u.id,
                u.username,
                u.original_email,
                coalesce(
                    array_agg(distinct aur.role_code order by aur.role_code)
                    filter (where aur.role_code is not null),
                    array[]::varchar[]
                ) as role_codes,
                exists (select 1 from password_credential pc where pc.user_id = u.id) as has_password,
                exists (select 1 from account_provider_identity api where api.user_id = u.id and api.provider = 'google') as has_google,
                coalesce(tf.status, 'NONE') as mfa_status,
                (select count(*) from student_course sc where sc.user_id = u.id)::int as enrolled_count,
                u.created_at
            from app_user u
            left join app_user_role aur on aur.user_id = u.id
            left join user_totp_factor tf on tf.user_id = u.id
            where (cast(:like as text) is null
                   or lower(u.username) like :like
                   or lower(u.canonical_email) like :like)
              and (cast(:roleFilter as text) is null
                   or exists (
                       select 1 from app_user_role r2
                       where r2.user_id = u.id and r2.role_code = :roleFilter
                   ))
            group by u.id, u.username, u.original_email, tf.status, u.created_at
            order by u.created_at desc, u.username asc
            limit :limit
            """)
        .param("like", like)
        .param("roleFilter", roleFilter)
        .param("limit", limit)
        .query((rs, row) -> mapUser(rs))
        .list();
  }

  public Optional<AdminUserItem> findUser(UUID userId) {
    return jdbc.sql(
            """
            select
                u.id,
                u.username,
                u.original_email,
                coalesce(
                    array_agg(distinct aur.role_code order by aur.role_code)
                    filter (where aur.role_code is not null),
                    array[]::varchar[]
                ) as role_codes,
                exists (select 1 from password_credential pc where pc.user_id = u.id) as has_password,
                exists (select 1 from account_provider_identity api where api.user_id = u.id and api.provider = 'google') as has_google,
                coalesce(tf.status, 'NONE') as mfa_status,
                (select count(*) from student_course sc where sc.user_id = u.id)::int as enrolled_count,
                u.created_at
            from app_user u
            left join app_user_role aur on aur.user_id = u.id
            left join user_totp_factor tf on tf.user_id = u.id
            where u.id = :userId
            group by u.id, u.username, u.original_email, tf.status, u.created_at
            """)
        .param("userId", userId)
        .query((rs, row) -> mapUser(rs))
        .optional();
  }

  public int countAdmins() {
    return jdbc.sql("select count(distinct user_id)::int from app_user_role where role_code = 'ADMIN'")
        .query(Integer.class)
        .single();
  }

  public boolean userHasRole(UUID userId, String roleCode) {
    return jdbc.sql(
            "select exists (select 1 from app_user_role where user_id = :userId and role_code = :roleCode)")
        .param("userId", userId)
        .param("roleCode", roleCode)
        .query(Boolean.class)
        .single();
  }

  public void replaceUserRoles(UUID userId, List<String> roleCodes) {
    jdbc.sql("delete from app_user_role where user_id = :userId")
        .param("userId", userId)
        .update();
    for (String role : roleCodes) {
      jdbc.sql(
              """
              insert into app_user_role (user_id, role_code)
              values (:userId, :roleCode)
              on conflict do nothing
              """)
          .param("userId", userId)
          .param("roleCode", role)
          .update();
    }
  }

  public boolean resetUserMfa(UUID userId) {
    return jdbc.sql("delete from user_totp_factor where user_id = :userId")
            .param("userId", userId)
            .update()
        > 0;
  }

  public List<AdminClassItem> listClasses(String search, String status, String semester) {
    String like = search == null || search.isBlank() ? null : "%" + search.strip().toLowerCase() + "%";
    String statusFilter = status == null || status.isBlank() ? null : status.strip().toLowerCase();
    String semesterFilter =
        semester == null || semester.isBlank() ? null : semester.strip();
    List<AdminClassItem> courses =
        jdbc.sql(
                """
                select
                    c.id,
                    c.name,
                    c.code,
                    c.description,
                    c.lecturer_name,
                    c.teaching_assistants,
                    c.semester,
                    c.academic_year,
                    c.academic_level,
                    c.bylaws_year,
                    c.status,
                    (select count(*) from student_course sc where sc.course_id = c.id)::int as member_count,
                    (select count(*) from course_enrollment_request cer where cer.course_id = c.id and cer.status = 'pending')::int as pending_count,
                    (select count(*) from resource r where r.course_id = c.id)::int as resource_count,
                    (select count(*) from course_lecture_schedule cls where cls.course_id = c.id)::int as schedule_count,
                    (select count(*) from course_event ce where ce.course_id = c.id)::int as event_count,
                    c.created_at
                from course c
                where (cast(:like as text) is null
                       or lower(c.name) like :like
                       or lower(coalesce(c.code, '')) like :like)
                  and (cast(:statusFilter as text) is null or c.status = :statusFilter)
                  and (cast(:semesterFilter as text) is null
                       or lower(btrim(c.semester)) = lower(:semesterFilter))
                order by c.created_at desc, c.name asc
                """)
            .param("like", like)
            .param("statusFilter", statusFilter)
            .param("semesterFilter", semesterFilter)
            .query((rs, row) -> mapClass(rs, List.of()))
            .list();

    if (courses.isEmpty()) return courses;
    Map<UUID, List<ClassLeaderSummary>> leadersByCourse = loadLeadersByCourse();
    return courses.stream()
        .map(
            item ->
                new AdminClassItem(
                    item.id(),
                    item.name(),
                    item.code(),
                    item.description(),
                    item.lecturerName(),
                    item.teachingAssistants(),
                    item.semester(),
                    item.academicYear(),
                    item.academicLevel(),
                    item.bylawsYear(),
                    item.status(),
                    item.memberCount(),
                    item.pendingRequestsCount(),
                    item.resourceCount(),
                    item.scheduleCount(),
                    item.eventCount(),
                    leadersByCourse.getOrDefault(item.id(), List.of()),
                    item.createdAt()))
        .toList();
  }

  public Optional<AdminClassItem> findClass(UUID courseId) {
    Optional<AdminClassItem> base =
        jdbc.sql(
                """
                select
                    c.id,
                    c.name,
                    c.code,
                    c.description,
                    c.lecturer_name,
                    c.teaching_assistants,
                    c.semester,
                    c.academic_year,
                    c.academic_level,
                    c.bylaws_year,
                    c.status,
                    (select count(*) from student_course sc where sc.course_id = c.id)::int as member_count,
                    (select count(*) from course_enrollment_request cer where cer.course_id = c.id and cer.status = 'pending')::int as pending_count,
                    (select count(*) from resource r where r.course_id = c.id)::int as resource_count,
                    (select count(*) from course_lecture_schedule cls where cls.course_id = c.id)::int as schedule_count,
                    (select count(*) from course_event ce where ce.course_id = c.id)::int as event_count,
                    c.created_at
                from course c
                where c.id = :courseId
                """)
            .param("courseId", courseId)
            .query((rs, row) -> mapClass(rs, List.of()))
            .optional();
    return base.map(
        item ->
            new AdminClassItem(
                item.id(),
                item.name(),
                item.code(),
                item.description(),
                item.lecturerName(),
                item.teachingAssistants(),
                item.semester(),
                item.academicYear(),
                item.academicLevel(),
                item.bylawsYear(),
                item.status(),
                item.memberCount(),
                item.pendingRequestsCount(),
                item.resourceCount(),
                item.scheduleCount(),
                item.eventCount(),
                loadLeadersForCourse(courseId),
                item.createdAt()));
  }

  public UUID insertClass(
      String name,
      String code,
      String description,
      String lecturerName,
      String teachingAssistants,
      String semester,
      String academicYear,
      Integer academicLevel,
      Integer bylawsYear,
      String status) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into course (
                id, name, code, description, lecturer_name, teaching_assistants,
                semester, academic_year, academic_level, bylaws_year, status
            )
            values (
                :id, :name, :code, :description, :lecturerName, :teachingAssistants,
                :semester, :academicYear, :academicLevel, :bylawsYear, :status
            )
            """)
        .param("id", id)
        .param("name", name)
        .param("code", code)
        .param("description", description)
        .param("lecturerName", lecturerName)
        .param("teachingAssistants", teachingAssistants)
        .param("semester", semester)
        .param("academicYear", academicYear)
        .param("academicLevel", academicLevel)
        .param("bylawsYear", bylawsYear)
        .param("status", status)
        .update();
    return id;
  }

  public boolean updateClass(
      UUID courseId,
      String name,
      String code,
      String description,
      String lecturerName,
      String teachingAssistants,
      String semester,
      String academicYear,
      Integer academicLevel,
      Integer bylawsYear,
      String status) {
    return jdbc.sql(
                """
                update course
                set name = :name,
                    code = :code,
                    description = :description,
                    lecturer_name = :lecturerName,
                    teaching_assistants = :teachingAssistants,
                    semester = :semester,
                    academic_year = :academicYear,
                    academic_level = :academicLevel,
                    bylaws_year = :bylawsYear,
                    status = :status
                where id = :courseId
                """)
            .param("courseId", courseId)
            .param("name", name)
            .param("code", code)
            .param("description", description)
            .param("lecturerName", lecturerName)
            .param("teachingAssistants", teachingAssistants)
            .param("semester", semester)
            .param("academicYear", academicYear)
            .param("academicLevel", academicLevel)
            .param("bylawsYear", bylawsYear)
            .param("status", status)
            .update()
        > 0;
  }

  public void assignClassRole(UUID courseId, UUID userId, String classRole) {
    jdbc.sql(
            """
            insert into student_course (user_id, course_id, class_role)
            values (:userId, :courseId, :classRole)
            on conflict (user_id, course_id) do update set class_role = excluded.class_role
            """)
        .param("userId", userId)
        .param("courseId", courseId)
        .param("classRole", classRole)
        .update();

    if ("STUDENT".equals(classRole)) {
      jdbc.sql("delete from course_admin where course_id = :courseId and user_id = :userId")
          .param("courseId", courseId)
          .param("userId", userId)
          .update();
    } else {
      String label =
          switch (classRole) {
            case "LEADER" -> "Class Leader";
            case "MODERATOR" -> "Moderator";
            default -> throw new IllegalArgumentException("Unsupported class role: " + classRole);
          };
      jdbc.sql(
              """
              insert into course_admin (course_id, user_id, role_label)
              values (:courseId, :userId, :label)
              on conflict (course_id, user_id) do update set role_label = excluded.role_label
              """)
          .param("courseId", courseId)
          .param("userId", userId)
          .param("label", label)
          .update();
    }
  }

  public List<AdminEnrollmentRequestItem> listEnrollmentRequests(String status) {
    String statusFilter = status == null || status.isBlank() ? null : status.strip().toLowerCase();
    return jdbc.sql(
            """
            select
                cer.id,
                cer.course_id,
                c.name as course_name,
                c.code as course_code,
                cer.user_id,
                u.username,
                u.original_email,
                cer.status,
                cer.note,
                cer.rejection_reason,
                cer.created_at,
                cer.reviewed_at
            from course_enrollment_request cer
            join course c on c.id = cer.course_id
            join app_user u on u.id = cer.user_id
            where (cast(:statusFilter as text) is null or cer.status = :statusFilter)
            order by
                case cer.status when 'pending' then 0 else 1 end,
                cer.created_at desc
            limit 100
            """)
        .param("statusFilter", statusFilter)
        .query(
            (rs, row) ->
                new AdminEnrollmentRequestItem(
                    rs.getObject("id", UUID.class),
                    rs.getObject("course_id", UUID.class),
                    rs.getString("course_name"),
                    rs.getString("course_code"),
                    rs.getObject("user_id", UUID.class),
                    rs.getString("username"),
                    rs.getString("original_email"),
                    rs.getString("status"),
                    rs.getString("note"),
                    rs.getString("rejection_reason"),
                    rs.getObject("created_at", OffsetDateTime.class),
                    rs.getObject("reviewed_at", OffsetDateTime.class)))
        .list();
  }

  public Optional<AdminEnrollmentRequestItem> findEnrollmentRequest(UUID requestId) {
    return jdbc.sql(
            """
            select
                cer.id,
                cer.course_id,
                c.name as course_name,
                c.code as course_code,
                cer.user_id,
                u.username,
                u.original_email,
                cer.status,
                cer.note,
                cer.rejection_reason,
                cer.created_at,
                cer.reviewed_at
            from course_enrollment_request cer
            join course c on c.id = cer.course_id
            join app_user u on u.id = cer.user_id
            where cer.id = :requestId
            """)
        .param("requestId", requestId)
        .query(
            (rs, row) ->
                new AdminEnrollmentRequestItem(
                    rs.getObject("id", UUID.class),
                    rs.getObject("course_id", UUID.class),
                    rs.getString("course_name"),
                    rs.getString("course_code"),
                    rs.getObject("user_id", UUID.class),
                    rs.getString("username"),
                    rs.getString("original_email"),
                    rs.getString("status"),
                    rs.getString("note"),
                    rs.getString("rejection_reason"),
                    rs.getObject("created_at", OffsetDateTime.class),
                    rs.getObject("reviewed_at", OffsetDateTime.class)))
        .optional();
  }

  public void reviewEnrollmentRequest(
      UUID requestId,
      UUID courseId,
      UUID userId,
      UUID reviewerId,
      String decision,
      String rejectionReason) {
    jdbc.sql(
            """
            update course_enrollment_request
            set status = :status,
                reviewed_by = :reviewerId,
                reviewed_at = current_timestamp,
                rejection_reason = :rejectionReason,
                updated_at = current_timestamp
            where id = :requestId
            """)
        .param("requestId", requestId)
        .param("status", decision)
        .param("reviewerId", reviewerId)
        .param("rejectionReason", "rejected".equals(decision) ? rejectionReason : null)
        .update();

    if ("approved".equals(decision)) {
      jdbc.sql(
              """
              insert into student_course (user_id, course_id, class_role)
              values (:userId, :courseId, 'STUDENT')
              on conflict (user_id, course_id) do nothing
              """)
          .param("userId", userId)
          .param("courseId", courseId)
          .update();
    }
  }

  public List<AdminResourceItem> listResources(
      String search, UUID courseId, boolean cachedOnly) {
    String like = search == null || search.isBlank() ? null : "%" + search.strip().toLowerCase() + "%";
    return jdbc.sql(
            """
            select
                r.id,
                r.course_id,
                c.name as course_name,
                c.code as course_code,
                r.kind,
                r.title,
                r.resource_url,
                r.is_released,
                (rfc.resource_id is not null) as cached,
                rfc.size_bytes,
                rfc.fetched_at,
                r.created_at
            from resource r
            join course c on c.id = r.course_id
            left join resource_file_cache rfc on rfc.resource_id = r.id
            where (cast(:like as text) is null
                   or lower(r.title) like :like
                   or lower(c.name) like :like
                   or lower(coalesce(c.code, '')) like :like)
              and (cast(:courseId as uuid) is null or r.course_id = :courseId)
              and (not :cachedOnly or rfc.resource_id is not null)
            order by r.created_at desc
            limit 100
            """)
        .param("like", like)
        .param("courseId", courseId)
        .param("cachedOnly", cachedOnly)
        .query((rs, row) -> mapResource(rs))
        .list();
  }

  public Optional<AdminResourceItem> findResource(UUID resourceId) {
    return jdbc.sql(
            """
            select
                r.id,
                r.course_id,
                c.name as course_name,
                c.code as course_code,
                r.kind,
                r.title,
                r.resource_url,
                r.is_released,
                (rfc.resource_id is not null) as cached,
                rfc.size_bytes,
                rfc.fetched_at,
                r.created_at
            from resource r
            join course c on c.id = r.course_id
            left join resource_file_cache rfc on rfc.resource_id = r.id
            where r.id = :resourceId
            """)
        .param("resourceId", resourceId)
        .query((rs, row) -> mapResource(rs))
        .optional();
  }

  public boolean setResourceReleased(UUID resourceId, boolean released) {
    return jdbc.sql(
                """
                update resource
                set is_released = :released,
                    updated_at = current_timestamp
                where id = :resourceId
                """)
            .param("resourceId", resourceId)
            .param("released", released)
            .update()
        > 0;
  }

  public List<OpenChatReportItem> listOpenReports() {
    return jdbc.sql(
            """
            select
                rep.id,
                rep.message_id,
                rm.id as room_id,
                rm.class_id,
                coalesce(c.name, 'Class') as course_name,
                rm.room_type,
                msg.body as message_body,
                msg.status as message_status,
                msg.user_id as message_author_id,
                coalesce(author.username, 'deleted-user') as message_author_username,
                rep.reporter_id,
                coalesce(reporter.username, 'user') as reporter_username,
                rep.reason,
                rep.note,
                rep.status,
                rep.created_at
            from chat_reports rep
            join chat_messages msg on msg.id = rep.message_id
            join chat_rooms rm on rm.id = msg.room_id
            left join course c on c.id = rm.class_id
            left join app_user author on author.id = msg.user_id
            left join app_user reporter on reporter.id = rep.reporter_id
            where rep.status = 'OPEN'
            order by rep.created_at desc
            limit 100
            """)
        .query(
            (rs, row) ->
                new OpenChatReportItem(
                    rs.getObject("id", UUID.class),
                    rs.getObject("message_id", UUID.class),
                    rs.getObject("room_id", UUID.class),
                    rs.getObject("class_id", UUID.class),
                    rs.getString("course_name"),
                    rs.getString("room_type"),
                    rs.getString("message_body"),
                    rs.getString("message_status"),
                    rs.getObject("message_author_id", UUID.class),
                    rs.getString("message_author_username"),
                    rs.getObject("reporter_id", UUID.class),
                    rs.getString("reporter_username"),
                    rs.getString("reason"),
                    rs.getString("note"),
                    rs.getString("status"),
                    rs.getObject("created_at", OffsetDateTime.class)))
        .list();
  }

  public record ReportTarget(
      UUID id, UUID messageId, UUID roomId, UUID classId, UUID messageAuthorId, String status) {}

  public Optional<ReportTarget> findReport(UUID reportId) {
    return jdbc.sql(
            """
            select
                rep.id,
                rep.message_id,
                rm.id as room_id,
                rm.class_id,
                msg.user_id as message_author_id,
                rep.status
            from chat_reports rep
            join chat_messages msg on msg.id = rep.message_id
            join chat_rooms rm on rm.id = msg.room_id
            where rep.id = :reportId
            """)
        .param("reportId", reportId)
        .query(
            (rs, row) ->
                new ReportTarget(
                    rs.getObject("id", UUID.class),
                    rs.getObject("message_id", UUID.class),
                    rs.getObject("room_id", UUID.class),
                    rs.getObject("class_id", UUID.class),
                    rs.getObject("message_author_id", UUID.class),
                    rs.getString("status")))
        .optional();
  }

  public void resolveReport(
      ReportTarget target, UUID adminId, String status, boolean deleteMessage, String reason) {
    jdbc.sql(
            """
            update chat_reports
            set status = :status,
                reviewed_by = :adminId,
                reviewed_at = current_timestamp
            where id = :reportId
            """)
        .param("reportId", target.id())
        .param("status", status)
        .param("adminId", adminId)
        .update();

    if (deleteMessage) {
      jdbc.sql(
              """
              update chat_messages
              set status = 'REMOVED_BY_MODERATOR',
                  deleted_at = current_timestamp,
                  deleted_by = :adminId
              where id = :messageId
              """)
          .param("messageId", target.messageId())
          .param("adminId", adminId)
          .update();
    }

    jdbc.sql(
            """
            insert into chat_moderation_log (
                class_id, room_id, message_id, actor_id, target_user_id, action, reason
            )
            values (
                :classId, :roomId, :messageId, :actorId, :targetUserId, :action, :reason
            )
            """)
        .param("classId", target.classId())
        .param("roomId", target.roomId())
        .param("messageId", target.messageId())
        .param("actorId", adminId)
        .param("targetUserId", target.messageAuthorId())
        .param("action", deleteMessage ? "DELETE_MESSAGE" : "REVIEW_REPORT")
        .param("reason", reason)
        .update();
  }

  public List<LockedRoomItem> listLockedRooms() {
    return jdbc.sql(
            """
            select
                rm.id,
                rm.class_id,
                coalesce(c.name, 'Class') as course_name,
                rm.room_type,
                rm.created_at
            from chat_rooms rm
            left join course c on c.id = rm.class_id
            where rm.is_locked
            order by rm.created_at desc
            """)
        .query(
            (rs, row) ->
                new LockedRoomItem(
                    rs.getObject("id", UUID.class),
                    rs.getObject("class_id", UUID.class),
                    rs.getString("course_name"),
                    rs.getString("room_type"),
                    rs.getObject("created_at", OffsetDateTime.class)))
        .list();
  }

  public Optional<UUID> findRoomClassId(UUID roomId) {
    return jdbc.sql("select class_id from chat_rooms where id = :roomId")
        .param("roomId", roomId)
        .query(UUID.class)
        .optional();
  }

  public void setRoomLocked(UUID roomId, UUID classId, UUID adminId, boolean locked, String reason) {
    jdbc.sql("update chat_rooms set is_locked = :locked where id = :roomId")
        .param("roomId", roomId)
        .param("locked", locked)
        .update();
    jdbc.sql(
            """
            insert into chat_moderation_log (class_id, room_id, actor_id, action, reason)
            values (:classId, :roomId, :actorId, :action, :reason)
            """)
        .param("classId", classId)
        .param("roomId", roomId)
        .param("actorId", adminId)
        .param("action", locked ? "LOCK_ROOM" : "UNLOCK_ROOM")
        .param("reason", reason)
        .update();
  }

  public List<ActiveMuteItem> listActiveMutes() {
    return jdbc.sql(
            """
            select
                m.id,
                m.class_id,
                coalesce(c.name, 'Class') as course_name,
                m.user_id,
                coalesce(u.username, 'user') as username,
                coalesce(actor.username, 'moderator') as muted_by_username,
                m.reason,
                m.expires_at,
                m.created_at
            from chat_mutes m
            left join course c on c.id = m.class_id
            left join app_user u on u.id = m.user_id
            left join app_user actor on actor.id = m.muted_by
            where m.lifted_at is null
              and (m.expires_at is null or m.expires_at > now())
            order by m.created_at desc
            limit 100
            """)
        .query(
            (rs, row) ->
                new ActiveMuteItem(
                    rs.getObject("id", UUID.class),
                    rs.getObject("class_id", UUID.class),
                    rs.getString("course_name"),
                    rs.getObject("user_id", UUID.class),
                    rs.getString("username"),
                    rs.getString("muted_by_username"),
                    rs.getString("reason"),
                    rs.getObject("expires_at", OffsetDateTime.class),
                    rs.getObject("created_at", OffsetDateTime.class)))
        .list();
  }

  public record MuteTarget(UUID id, UUID classId, UUID userId) {}

  public Optional<MuteTarget> findActiveMute(UUID muteId) {
    return jdbc.sql(
            """
            select id, class_id, user_id
            from chat_mutes
            where id = :muteId and lifted_at is null
            """)
        .param("muteId", muteId)
        .query(
            (rs, row) ->
                new MuteTarget(
                    rs.getObject("id", UUID.class),
                    rs.getObject("class_id", UUID.class),
                    rs.getObject("user_id", UUID.class)))
        .optional();
  }

  public void liftMute(MuteTarget target, UUID adminId) {
    jdbc.sql("update chat_mutes set lifted_at = current_timestamp where id = :muteId")
        .param("muteId", target.id())
        .update();
    jdbc.sql(
            """
            insert into chat_moderation_log (class_id, actor_id, target_user_id, action, reason)
            values (:classId, :actorId, :targetUserId, 'UNMUTE_USER', 'Lifted from admin console')
            """)
        .param("classId", target.classId())
        .param("actorId", adminId)
        .param("targetUserId", target.userId())
        .update();
  }

  public void recordAudit(
      UUID actorId,
      String action,
      String targetType,
      UUID targetId,
      String summary,
      String reason) {
    jdbc.sql(
            """
            insert into admin_audit_log (
                actor_id, action, target_type, target_id, summary, reason
            )
            values (:actorId, :action, :targetType, :targetId, :summary, :reason)
            """)
        .param("actorId", actorId)
        .param("action", action)
        .param("targetType", targetType)
        .param("targetId", targetId)
        .param("summary", summary)
        .param("reason", reason)
        .update();
  }

  public List<AuditLogEntry> listAuditLogs(String action, int limit) {
    String actionFilter = action == null || action.isBlank() ? null : action.strip().toUpperCase();
    return jdbc.sql(
            """
            select
                l.id,
                l.actor_id,
                coalesce(u.username, 'system') as actor_username,
                l.action,
                l.target_type,
                l.target_id,
                l.summary,
                l.reason,
                l.created_at
            from admin_audit_log l
            left join app_user u on u.id = l.actor_id
            where (cast(:actionFilter as text) is null or l.action = :actionFilter)
            order by l.created_at desc
            limit :limit
            """)
        .param("actionFilter", actionFilter)
        .param("limit", limit)
        .query(
            (rs, row) ->
                new AuditLogEntry(
                    rs.getObject("id", UUID.class),
                    rs.getObject("actor_id", UUID.class),
                    rs.getString("actor_username"),
                    rs.getString("action"),
                    rs.getString("target_type"),
                    rs.getObject("target_id", UUID.class),
                    rs.getString("summary"),
                    rs.getString("reason"),
                    rs.getObject("created_at", OffsetDateTime.class)))
        .list();
  }

  private Map<UUID, List<ClassLeaderSummary>> loadLeadersByCourse() {
    Map<UUID, List<ClassLeaderSummary>> grouped = new LinkedHashMap<>();
    jdbc.sql(
            """
            select sc.course_id, sc.user_id, u.username, sc.class_role
            from student_course sc
            join app_user u on u.id = sc.user_id
            where sc.class_role in ('LEADER', 'MODERATOR')
            order by
                case sc.class_role when 'LEADER' then 0 else 1 end,
                u.username asc
            """)
        .query(
            (rs, row) -> {
              UUID courseId = rs.getObject("course_id", UUID.class);
              grouped
                  .computeIfAbsent(courseId, ignored -> new ArrayList<>())
                  .add(
                      new ClassLeaderSummary(
                          rs.getObject("user_id", UUID.class),
                          rs.getString("username"),
                          rs.getString("class_role")));
              return null;
            })
        .list();
    return grouped;
  }

  private List<ClassLeaderSummary> loadLeadersForCourse(UUID courseId) {
    return jdbc.sql(
            """
            select sc.user_id, u.username, sc.class_role
            from student_course sc
            join app_user u on u.id = sc.user_id
            where sc.course_id = :courseId
              and sc.class_role in ('LEADER', 'MODERATOR')
            order by
                case sc.class_role when 'LEADER' then 0 else 1 end,
                u.username asc
            """)
        .param("courseId", courseId)
        .query(
            (rs, row) ->
                new ClassLeaderSummary(
                    rs.getObject("user_id", UUID.class),
                    rs.getString("username"),
                    rs.getString("class_role")))
        .list();
  }

  private static AdminUserItem mapUser(ResultSet rs) throws SQLException {
    Array sqlArray = rs.getArray("role_codes");
    List<String> roles =
        sqlArray == null
            ? List.of()
            : Arrays.stream((String[]) sqlArray.getArray()).toList();
    return new AdminUserItem(
        rs.getObject("id", UUID.class),
        rs.getString("username"),
        rs.getString("original_email"),
        roles,
        rs.getBoolean("has_password"),
        rs.getBoolean("has_google"),
        rs.getString("mfa_status"),
        rs.getInt("enrolled_count"),
        rs.getObject("created_at", OffsetDateTime.class));
  }

  private static AdminClassItem mapClass(ResultSet rs, List<ClassLeaderSummary> leaders)
      throws SQLException {
    return new AdminClassItem(
        rs.getObject("id", UUID.class),
        rs.getString("name"),
        rs.getString("code"),
        rs.getString("description"),
        rs.getString("lecturer_name"),
        rs.getString("teaching_assistants"),
        rs.getString("semester"),
        rs.getString("academic_year"),
        (Integer) rs.getObject("academic_level"),
        (Integer) rs.getObject("bylaws_year"),
        rs.getString("status"),
        rs.getInt("member_count"),
        rs.getInt("pending_count"),
        rs.getInt("resource_count"),
        rs.getInt("schedule_count"),
        rs.getInt("event_count"),
        leaders,
        rs.getObject("created_at", OffsetDateTime.class));
  }

  private static AdminResourceItem mapResource(ResultSet rs) throws SQLException {
    long size = rs.getLong("size_bytes");
    Long cachedBytes = rs.wasNull() ? null : size;
    return new AdminResourceItem(
        rs.getObject("id", UUID.class),
        rs.getObject("course_id", UUID.class),
        rs.getString("course_name"),
        rs.getString("course_code"),
        rs.getString("kind"),
        rs.getString("title"),
        rs.getString("resource_url"),
        rs.getBoolean("is_released"),
        rs.getBoolean("cached"),
        cachedBytes,
        rs.getObject("fetched_at", OffsetDateTime.class),
        rs.getObject("created_at", OffsetDateTime.class));
  }
}
