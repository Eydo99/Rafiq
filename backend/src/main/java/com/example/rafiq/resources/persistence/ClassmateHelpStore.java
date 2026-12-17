package com.example.rafiq.resources.persistence;

import com.example.rafiq.resources.api.WorkspaceResourceDtos.ClassmateHelpItem;
import com.example.rafiq.resources.api.WorkspaceResourceDtos.HelpVoteResponse;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ClassmateHelpStore {
  public record HelpTarget(
      UUID resourceId, UUID courseId, String kind, boolean released, boolean enrolled) {}

  public record ModerationTarget(
      UUID helpId, UUID courseId, boolean enrolled, String memberRole) {}

  public record VoteTarget(UUID helpId, UUID courseId, String status, boolean enrolled) {}

  private static final String SELECT_ITEMS =
      """
      select
          h.id,
          h.resource_id,
          r.kind as resource_kind,
          r.title as resource_title,
          r.course_id,
          c.name as course_name,
          u.username as author_name,
          (h.author_id = :viewer) as authored_by_viewer,
          h.title,
          h.category,
          h.body,
          h.resource_url,
          h.status,
          coalesce(vc.cnt, 0) as helpful_count,
          exists (
              select 1 from classmate_help_vote mv
              where mv.help_id = h.id and mv.user_id = :viewer
          ) as viewer_helped,
          a.due_at,
          h.created_at
      from classmate_help h
      join resource r on r.id = h.resource_id
      join course c on c.id = r.course_id
      join app_user u on u.id = h.author_id
      left join resource_assignment a on a.resource_id = r.id
      left join lateral (
          select count(*)::int as cnt
          from classmate_help_vote v
          where v.help_id = h.id
      ) vc on true
      """;

  private final JdbcClient jdbc;

  public ClassmateHelpStore(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public Optional<HelpTarget> findResourceTarget(UUID resourceId, UUID studentId) {
    return jdbc.sql(
            """
            select
                r.id as resource_id,
                r.course_id,
                r.kind,
                r.is_released as released,
                (sc.user_id is not null) as enrolled
            from resource r
            left join student_course sc on sc.course_id = r.course_id and sc.user_id = :student
            where r.id = :resourceId
            """)
        .param("resourceId", resourceId)
        .param("student", studentId)
        .query(
            (rs, row) ->
                new HelpTarget(
                    rs.getObject("resource_id", UUID.class),
                    rs.getObject("course_id", UUID.class),
                    rs.getString("kind"),
                    rs.getBoolean("released"),
                    rs.getBoolean("enrolled")))
        .optional();
  }

  public Optional<ModerationTarget> findModerationTarget(UUID helpId, UUID actorId) {
    return jdbc.sql(
            """
            select
                h.id as help_id,
                r.course_id,
                (sc.user_id is not null) as enrolled,
                sc.member_role
            from classmate_help h
            join resource r on r.id = h.resource_id
            left join student_course sc on sc.course_id = r.course_id and sc.user_id = :actor
            where h.id = :helpId
            """)
        .param("helpId", helpId)
        .param("actor", actorId)
        .query(
            (rs, row) ->
                new ModerationTarget(
                    rs.getObject("help_id", UUID.class),
                    rs.getObject("course_id", UUID.class),
                    rs.getBoolean("enrolled"),
                    rs.getString("member_role")))
        .optional();
  }

  public Optional<VoteTarget> findVoteTarget(UUID helpId, UUID voterId) {
    return jdbc.sql(
            """
            select
                h.id as help_id,
                r.course_id,
                h.status,
                (sc.user_id is not null) as enrolled
            from classmate_help h
            join resource r on r.id = h.resource_id
            left join student_course sc on sc.course_id = r.course_id and sc.user_id = :voter
            where h.id = :helpId and r.is_released
            """)
        .param("helpId", helpId)
        .param("voter", voterId)
        .query(
            (rs, row) ->
                new VoteTarget(
                    rs.getObject("help_id", UUID.class),
                    rs.getObject("course_id", UUID.class),
                    rs.getString("status"),
                    rs.getBoolean("enrolled")))
        .optional();
  }

  public boolean canModerateAnyCourse(UUID userId, Set<String> roleCodes, UUID courseId) {
    if (roleCodes.contains("ADMIN")) {
      return true;
    }
    boolean hasGlobalModRole =
        roleCodes.contains("CLASS_LEADER") || roleCodes.contains("MODERATOR");
    return Boolean.TRUE.equals(
        jdbc.sql(
                """
                select exists (
                    select 1
                    from student_course sc
                    where sc.user_id = :userId
                      and (cast(:courseId as uuid) is null or sc.course_id = :courseId)
                      and (
                        sc.member_role in ('CLASS_LEADER', 'MODERATOR')
                        or :hasGlobalModRole
                      )
                )
                """)
            .param("userId", userId)
            .param("courseId", courseId)
            .param("hasGlobalModRole", hasGlobalModRole)
            .query(Boolean.class)
            .single());
  }

  public List<ClassmateHelpItem> listForOverview(UUID viewerId, UUID courseId, String scope) {
    String sql =
        SELECT_ITEMS
            + """
            join student_course sc on sc.course_id = r.course_id and sc.user_id = :viewer
            where r.is_released
              and (cast(:courseId as uuid) is null or r.course_id = :courseId)
              and (
                (:scope = 'class' and h.status = 'approved')
                or (
                  :scope = 'mine'
                  and (
                    h.author_id = :viewer
                    or (
                      h.status = 'approved'
                      and exists (
                        select 1 from classmate_help_vote v
                        where v.help_id = h.id and v.user_id = :viewer
                      )
                    )
                  )
                )
              )
            order by
              case when a.due_at is not null and a.due_at >= now() then 0 else 1 end asc,
              case when a.due_at is not null and a.due_at >= now() then a.due_at end asc,
              helpful_count desc,
              h.created_at desc,
              h.id asc
            limit 20
            """;
    return jdbc.sql(sql)
        .param("viewer", viewerId)
        .param("courseId", courseId)
        .param("scope", scope)
        .query((rs, row) -> mapItem(rs))
        .list();
  }

  public List<ClassmateHelpItem> listPendingForModerator(
      UUID actorId, Set<String> roleCodes, UUID courseId) {
    boolean isAdmin = roleCodes.contains("ADMIN");
    boolean hasGlobalModRole =
        roleCodes.contains("CLASS_LEADER") || roleCodes.contains("MODERATOR");
    String sql =
        SELECT_ITEMS
            + """
            left join student_course sc on sc.course_id = r.course_id and sc.user_id = :viewer
            where r.is_released
              and h.status = 'pending'
              and (cast(:courseId as uuid) is null or r.course_id = :courseId)
              and (
                :isAdmin
                or (
                  sc.user_id is not null
                  and (
                    sc.member_role in ('CLASS_LEADER', 'MODERATOR')
                    or :hasGlobalModRole
                  )
                )
              )
            order by h.created_at asc, h.id asc
            limit 25
            """;
    return jdbc.sql(sql)
        .param("viewer", actorId)
        .param("courseId", courseId)
        .param("isAdmin", isAdmin)
        .param("hasGlobalModRole", hasGlobalModRole)
        .query((rs, row) -> mapItem(rs))
        .list();
  }

  public ClassmateHelpItem create(
      UUID authorId,
      UUID resourceId,
      String title,
      String category,
      String body,
      String resourceUrl) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into classmate_help (
                id, resource_id, author_id, title, category, body, resource_url, status, created_at
            ) values (
                :id, :resourceId, :authorId, :title, :category, :body, :resourceUrl, 'pending', clock_timestamp()
            )
            """)
        .param("id", id)
        .param("resourceId", resourceId)
        .param("authorId", authorId)
        .param("title", title)
        .param("category", category)
        .param("body", body)
        .param("resourceUrl", resourceUrl)
        .update();
    return findById(id, authorId).orElseThrow();
  }

  public Optional<ClassmateHelpItem> updateModeration(
      UUID helpId, UUID reviewerId, String status, String reason) {
    int updated =
        jdbc.sql(
                """
                update classmate_help
                set status = :status,
                    reviewed_by = :reviewerId,
                    reviewed_at = clock_timestamp(),
                    rejection_reason = :reason
                where id = :helpId
                """)
            .param("status", status)
            .param("reviewerId", reviewerId)
            .param("reason", reason)
            .param("helpId", helpId)
            .update();
    if (updated == 0) {
      return Optional.empty();
    }
    return findById(helpId, reviewerId);
  }

  public HelpVoteResponse addVote(UUID helpId, UUID voterId) {
    jdbc.sql(
            """
            insert into classmate_help_vote (help_id, user_id)
            values (:helpId, :voterId)
            on conflict (help_id, user_id) do nothing
            """)
        .param("helpId", helpId)
        .param("voterId", voterId)
        .update();
    return voteSummary(helpId, voterId);
  }

  public HelpVoteResponse removeVote(UUID helpId, UUID voterId) {
    jdbc.sql("delete from classmate_help_vote where help_id = :helpId and user_id = :voterId")
        .param("helpId", helpId)
        .param("voterId", voterId)
        .update();
    return voteSummary(helpId, voterId);
  }

  private HelpVoteResponse voteSummary(UUID helpId, UUID voterId) {
    return jdbc.sql(
            """
            select
                count(*)::int as helpful_count,
                coalesce(bool_or(user_id = :voterId), false) as viewer_helped
            from classmate_help_vote
            where help_id = :helpId
            """)
        .param("helpId", helpId)
        .param("voterId", voterId)
        .query(
            (rs, row) ->
                new HelpVoteResponse(
                    helpId, rs.getInt("helpful_count"), rs.getBoolean("viewer_helped")))
        .single();
  }

  private Optional<ClassmateHelpItem> findById(UUID helpId, UUID viewerId) {
    return jdbc.sql(SELECT_ITEMS + " where h.id = :helpId")
        .param("viewer", viewerId)
        .param("helpId", helpId)
        .query((rs, row) -> mapItem(rs))
        .optional();
  }

  private static ClassmateHelpItem mapItem(ResultSet rs) throws SQLException {
    return new ClassmateHelpItem(
        rs.getObject("id", UUID.class),
        rs.getObject("resource_id", UUID.class),
        rs.getString("resource_kind"),
        rs.getString("resource_title"),
        rs.getObject("course_id", UUID.class),
        rs.getString("course_name"),
        rs.getString("author_name"),
        rs.getBoolean("authored_by_viewer"),
        rs.getString("title"),
        rs.getString("category"),
        rs.getString("body"),
        rs.getString("resource_url"),
        rs.getString("status"),
        rs.getInt("helpful_count"),
        rs.getBoolean("viewer_helped"),
        rs.getObject("due_at", OffsetDateTime.class),
        rs.getObject("created_at", OffsetDateTime.class));
  }
}
