package com.example.rafiq.project.service;

import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.repository.ProjectRepository;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProjectAccessService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;

    public ProjectAccessService(
            ProjectRepository projectRepository,
            ProjectMemberRepository projectMemberRepository) {
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
    }

    public ProjectMember requireMember(UUID projectId, UUID userId) {
        if (!projectRepository.existsById(projectId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found");
        }
        ProjectMember member =
                projectMemberRepository
                        .findByIdProjectIdAndIdUserId(projectId, userId)
                        .orElseThrow(
                                () ->
                                        new ResponseStatusException(
                                                HttpStatus.FORBIDDEN,
                                                "You are not a member of this project"));
        if (member.getStatus() != ProjectMemberStatus.ACCEPTED) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Project membership is not accepted");
        }
        return member;
    }

    public ProjectMember requireOwner(UUID projectId, UUID userId) {
        ProjectMember member = requireMember(projectId, userId);
        if (member.getRole() != ProjectMemberRole.OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Only a project owner can perform this action");
        }
        return member;
    }
}
