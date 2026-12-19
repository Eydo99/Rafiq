package com.example.rafiq.project.service;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.project.dto.InviteProjectMemberRequest;
import com.example.rafiq.project.dto.PendingProjectInvitation;
import com.example.rafiq.project.dto.ProjectMemberInvitation;
import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.event.ProjectEvents;
import com.example.rafiq.project.exception.InvitationException;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.repository.ProjectRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProjectMemberService {

  private final ProjectAccessService accessService;
  private final ApplicationUserRepository userRepo;
  private final ProjectMemberRepository memberRepo;
  private final ProjectRepository projectRepo;
  private final ProjectEvents events;

  public ProjectMemberService(
      ProjectAccessService access,
      ApplicationUserRepository users,
      ProjectMemberRepository members,
      ProjectRepository projects,
      ProjectEvents events) {
    this.accessService = access;
    this.userRepo = users;
    this.memberRepo = members;
    this.projectRepo = projects;
    this.events = events;
  }

  @Transactional
  public void removeMember(UUID projectId, UUID actorId, UUID targetUserId) {
    // Serialize removals so two owners cannot both remove the last remaining owner.
    // get the project at which actor want to remove the target
    projectRepo
        .findForUpdate(projectId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));

    // get the actor who wants to remove the target
    ProjectMember actor = accessService.requireMember(projectId, actorId);

    // check if it's someone who wants to just leave the project
    boolean removingSelf = actorId.equals(targetUserId);

    // only owners can remove other collaborators
    if (!removingSelf && actor.getRole() != ProjectMemberRole.OWNER) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Only a project owner can remove another member");
    }

    // get the target to be deleted
    ProjectMember target =
        removingSelf
            ? actor
            : memberRepo
                .findByIdProjectIdAndIdUserId(projectId, targetUserId)
                .orElseThrow(
                    () ->
                        new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Project member not found"));

    // if this is the sole owner he can't be removed
    if (target.getRole() == ProjectMemberRole.OWNER
        && target.getStatus() == ProjectMemberStatus.ACCEPTED
        && memberRepo.countByIdProjectIdAndRoleAndStatus(
                projectId, ProjectMemberRole.OWNER, ProjectMemberStatus.ACCEPTED)
            <= 1) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "The project must have at least one accepted owner");
    }

    // remove the member from the project
    memberRepo.delete(target);
    if (target.getStatus() == ProjectMemberStatus.PENDING) {
      events.invitationsChanged(targetUserId);
      events.projectChanged(projectId);
    } else {
      events.projectChanged(projectId, targetUserId);
    }
  }

  // get all pending invitations for a user
  @Transactional(readOnly = true)
  public List<PendingProjectInvitation> listPendingInvitations(UUID userId) {
    return memberRepo.findPendingInvitations(userId).stream()
        .map(
            invitation ->
                new PendingProjectInvitation(
                    invitation.getProjectId(),
                    invitation.getProjectTitle(),
                    invitation.getCourseCode(),
                    invitation.getInvitedByUsername(),
                    ProjectMemberRole.valueOf(invitation.getRole())))
        .toList();
  }

  @Transactional
  public void acceptInvitation(UUID projectId, UUID userId) {
    requireUpdatedInvitation(memberRepo.acceptPendingInvitation(projectId, userId, Instant.now()));
    events.invitationsChanged(userId);
    events.projectChanged(projectId);
  }

  @Transactional
  public void declineInvitation(UUID projectId, UUID userId) {
    requireUpdatedInvitation(memberRepo.declinePendingInvitation(projectId, userId));
    events.invitationsChanged(userId);
    events.projectChanged(projectId);
  }

  private static void requireUpdatedInvitation(int changedRows) {
    if (changedRows == 0) {
      throw new InvitationException(
          HttpStatus.NOT_FOUND, "INVITATION_NOT_FOUND", "No pending invitation found");
    }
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
    events.invitationsChanged(inviteeId);
    events.projectChanged(projectId);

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
