package com.example.rafiq.project.repository;

import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.entity.ProjectMemberId;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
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

  interface AcceptedCollaborator {
    UUID getProjectId();

    UUID getUserId();

    String getUsername();

    ProjectMemberRole getRole();
  }
}
