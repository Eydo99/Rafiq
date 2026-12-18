package com.example.rafiq.project.repository;

import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.entity.ProjectMemberId;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, ProjectMemberId> {

    Optional<ProjectMember> findByIdProjectIdAndIdUserId(UUID projectId, UUID userId);

    List<ProjectMember> findByIdUserIdAndStatus(UUID userId, ProjectMemberStatus status);

    List<ProjectMember> findByIdProjectId(UUID projectId);

    List<ProjectMember> findByIdProjectIdAndStatus(UUID projectId, ProjectMemberStatus status);

    long countByIdProjectIdAndRoleAndStatus(
            UUID projectId, ProjectMemberRole role, ProjectMemberStatus status);
}
