package com.example.rafiq.project.repository;

import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.entity.ProjectMemberId;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, ProjectMemberId> {

  Optional<ProjectMember> findByIdProjectIdAndIdUserId(UUID projectId, UUID userId);

  @Modifying
  @Query(
      value =
          """
          insert into project_member (project_id, user_id, role, status, invited_by)
          values (:projectId, :userId, :role, 'PENDING', :invitedBy)
          on conflict (project_id, user_id) do nothing
          """,
      nativeQuery = true)
  int insertPendingInvitation(
      @Param("projectId") UUID projectId,
      @Param("userId") UUID userId,
      @Param("role") String role,
      @Param("invitedBy") UUID invitedBy);

  @Query(
      value =
          """
          select p.id as "projectId", p.title as "projectTitle", c.code as "courseCode",
                 inviter.username as "invitedByUsername", m.role as "role"
          from project_member m
          join project p on p.id = m.project_id
          left join course c on c.id = p.course_id
          left join app_user inviter on inviter.id = m.invited_by
          where m.user_id = :userId and m.status = 'PENDING'
          order by m.invited_at desc, p.id
          """,
      nativeQuery = true)
  List<PendingInvitation> findPendingInvitations(@Param("userId") UUID userId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      value =
          """
          update project_member
          set status = 'ACCEPTED', joined_at = :joinedAt
          where project_id = :projectId and user_id = :userId and status = 'PENDING'
          """,
      nativeQuery = true)
  int acceptPendingInvitation(
      @Param("projectId") UUID projectId,
      @Param("userId") UUID userId,
      @Param("joinedAt") Instant joinedAt);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      value =
          """
          delete from project_member
          where project_id = :projectId and user_id = :userId and status = 'PENDING'
          """,
      nativeQuery = true)
  int declinePendingInvitation(@Param("projectId") UUID projectId, @Param("userId") UUID userId);

  List<ProjectMember> findByIdUserIdAndStatus(UUID userId, ProjectMemberStatus status);

  List<ProjectMember> findByIdProjectId(UUID projectId);

  List<ProjectMember> findByIdProjectIdAndStatus(UUID projectId, ProjectMemberStatus status);

  long countByIdProjectIdAndRoleAndStatus(
      UUID projectId, ProjectMemberRole role, ProjectMemberStatus status);

  @Query(
      """
      select member.id.projectId as projectId, account.id as userId,
             account.username as username, member.role as role
      from ProjectMember member, ApplicationUserEntity account
      where account.id = member.id.userId
        and member.id.projectId in :projectIds
        and member.status = com.example.rafiq.project.enums.ProjectMemberStatus.ACCEPTED
      order by account.username, account.id
      """)
  List<AcceptedCollaborator> findAcceptedCollaborators(@Param("projectIds") List<UUID> projectIds);

  @Query(
      """
      select account.id as userId, account.username as username,
             member.role as role, member.status as status
      from ProjectMember member, ApplicationUserEntity account
      where account.id = member.id.userId
        and member.id.projectId = :projectId
        and (:includePending = true
          or member.status = com.example.rafiq.project.enums.ProjectMemberStatus.ACCEPTED)
      order by account.username, account.id
      """)
  List<ProjectMemberDetails> findProjectMemberDetails(
      @Param("projectId") UUID projectId, @Param("includePending") boolean includePending);

  interface ProjectMemberDetails {
    UUID getUserId();

    String getUsername();

    ProjectMemberRole getRole();

    ProjectMemberStatus getStatus();
  }

  interface AcceptedCollaborator {
    UUID getProjectId();

    UUID getUserId();

    String getUsername();

    ProjectMemberRole getRole();
  }

  interface PendingInvitation {
    UUID getProjectId();

    String getProjectTitle();

    String getCourseCode();

    String getInvitedByUsername();

    String getRole();
  }
}
