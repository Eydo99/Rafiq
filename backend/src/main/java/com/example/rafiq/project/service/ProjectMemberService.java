package com.example.rafiq.project.service;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.project.dto.InviteProjectMemberRequest;
import com.example.rafiq.project.dto.ProjectMemberInvitation;
import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.exception.InvitationException;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectMemberService {

  private final ProjectAccessService accessService;
  private final ApplicationUserRepository userRepo;
  private final ProjectMemberRepository memberRepo;

  public ProjectMemberService(
      ProjectAccessService access,
      ApplicationUserRepository users,
      ProjectMemberRepository members) {
    this.accessService = access;
    this.userRepo = users;
    this.memberRepo = members;
  }

  // invite a member to a project
  @Transactional
  public ProjectMemberInvitation invite(
      UUID projectId, UUID inviterId, InviteProjectMemberRequest request) {

    // Make sure that the inviter is an owner in that project
    accessService.requireOwner(projectId, inviterId);

    // get the entity of the invitee
    ApplicationUserEntity invitee =
        userRepo
            .findByUsername(request.username())
            .orElseThrow(
                () ->
                    new InvitationException(
                        HttpStatus.NOT_FOUND,
                        "USER_NOT_FOUND",
                        "No user found with that username"));

    // get the id of the invitee
    UUID inviteeId = invitee.getId();

    // inserted=1(successfully inserted)
    int inserted =
        memberRepo.insertPendingInvitation(projectId, inviteeId, request.role().name(), inviterId);

    // check if the invitee is already a member in the project being invited to
    var membership = memberRepo.findByIdProjectIdAndIdUserId(projectId, inviteeId);

    if (inserted == 0) {
      if (membership
          .filter(member -> member.getStatus() == ProjectMemberStatus.ACCEPTED)
          .isPresent()) {
        throw new InvitationException(
            HttpStatus.CONFLICT, "ALREADY_MEMBER", "This user is already a project member");
      }
      throw new InvitationException(
          HttpStatus.CONFLICT, "ALREADY_INVITED", "This user already has a pending invitation");
    }

    // get the  invitee membership
    ProjectMember invitation = membership.orElseThrow();

    return new ProjectMemberInvitation(
        projectId,
        inviteeId,
        invitee.getUsername(),
        invitation.getRole(),
        invitation.getStatus(),
        invitation.getInvitedBy(),
        invitation.getInvitedAt());
  }
}
