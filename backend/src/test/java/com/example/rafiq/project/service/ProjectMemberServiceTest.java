package com.example.rafiq.project.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.project.dto.InviteProjectMemberRequest;
import com.example.rafiq.project.dto.ProjectMemberInvitation;
import com.example.rafiq.project.entity.Project;
import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.entity.ProjectMemberId;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.event.ProjectEvents;
import com.example.rafiq.project.exception.InvitationException;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.repository.ProjectRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.web.server.ResponseStatusException;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ProjectMemberService.class, ProjectAccessService.class, ProjectEvents.class})
@RecordApplicationEvents
class ProjectMemberServiceTest {

  @Autowired private ProjectMemberService service;
  @Autowired private ApplicationUserRepository users;
  @Autowired private ProjectRepository projects;
  @Autowired private ProjectMemberRepository members;
  @Autowired private EntityManager entityManager;
  @Autowired private ApplicationEvents applicationEvents;

  private UUID ownerId;
  private UUID inviteeId;
  private UUID projectId;

  @BeforeEach
  void setUp() {
    ownerId = createUser("invite_test_owner");
    inviteeId = createUser("invite_test_recipient");
    projectId = projects.save(new Project("Invitations test", null, null, null, ownerId)).getId();
    addMembership(ownerId, ProjectMemberRole.OWNER, ProjectMemberStatus.ACCEPTED);
  }

  @Test
  void sendingAndCancelingAnInviteRefreshesOnlyTheInviteesInvitationList() {
    inviteRecipient(ProjectMemberRole.MEMBER);
    service.removeMember(projectId, ownerId, inviteeId);

    assertThat(
            applicationEvents.stream(ProjectEvents.Delivery.class)
                .filter(event -> event.notice().type() == ProjectEvents.Type.INVITATIONS_CHANGED)
                .toList())
        .hasSize(2)
        .allSatisfy(
            event -> {
              assertThat(event.recipients()).containsExactly(inviteeId);
              assertThat(event.notice().projectId()).isNull();
            });
  }

  @Test
  void createsPendingOwnerInvitationWithoutGrantingProjectAccess() {
    ProjectMemberInvitation invitation =
        service.invite(
            projectId,
            ownerId,
            new InviteProjectMemberRequest("@invite_test_recipient", ProjectMemberRole.OWNER));
    entityManager.clear();

    ProjectMember saved = members.findByIdProjectIdAndIdUserId(projectId, inviteeId).orElseThrow();
    assertThat(invitation.invitedAt()).isNotNull();
    assertThat(saved.getInvitedBy()).isEqualTo(ownerId);
    assertThat(saved.getRole()).isEqualTo(ProjectMemberRole.OWNER);
    assertThat(saved.getStatus()).isEqualTo(ProjectMemberStatus.PENDING);
    assertThat(saved.getJoinedAt()).isNull();
    assertThat(projects.findAllByAcceptedMember(inviteeId)).isEmpty();
  }

  @Test
  void rejectsDuplicatePendingInviteWithoutChangingItsRole() {
    var request = new InviteProjectMemberRequest("invite_test_recipient", ProjectMemberRole.MEMBER);
    assertThat(service.invite(projectId, ownerId, request).role())
        .isEqualTo(ProjectMemberRole.MEMBER);

    assertThatThrownBy(
            () ->
                service.invite(
                    projectId,
                    ownerId,
                    new InviteProjectMemberRequest(request.username(), ProjectMemberRole.OWNER)))
        .isInstanceOfSatisfying(
            InvitationException.class,
            exception -> {
              assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
              assertThat(exception.getCode()).isEqualTo("ALREADY_INVITED");
            });
    assertThat(members.findByIdProjectIdAndIdUserId(projectId, inviteeId).orElseThrow().getRole())
        .isEqualTo(ProjectMemberRole.MEMBER);
  }

  @Test
  void rejectsAcceptedMembersAndUnknownUsers() {
    addMembership(inviteeId, ProjectMemberRole.MEMBER, ProjectMemberStatus.ACCEPTED);

    assertThatThrownBy(
            () ->
                service.invite(
                    projectId,
                    ownerId,
                    new InviteProjectMemberRequest(
                        "invite_test_recipient", ProjectMemberRole.OWNER)))
        .isInstanceOfSatisfying(
            InvitationException.class,
            exception -> {
              assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
              assertThat(exception.getCode()).isEqualTo("ALREADY_MEMBER");
            });
    assertThatThrownBy(
            () ->
                service.invite(
                    projectId,
                    ownerId,
                    new InviteProjectMemberRequest(
                        "no_such_invite_test_user", ProjectMemberRole.MEMBER)))
        .isInstanceOfSatisfying(
            InvitationException.class,
            exception -> {
              assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
              assertThat(exception.getCode()).isEqualTo("USER_NOT_FOUND");
            });
  }

  @Test
  void listsOnlyTheInviteesPendingInvitationsWithProjectAndCourseDetails() {
    UUID courseId = UUID.randomUUID();
    entityManager
        .createNativeQuery(
            "insert into course (id, name, code) values (:id, 'Invitations course', 'INV101')")
        .setParameter("id", courseId)
        .executeUpdate();
    projects.findById(projectId).orElseThrow().setCourseId(courseId);
    entityManager.flush();
    inviteRecipient(ProjectMemberRole.MEMBER);

    assertThat(service.listPendingInvitations(inviteeId))
        .singleElement()
        .satisfies(
            invitation -> {
              assertThat(invitation.projectId()).isEqualTo(projectId);
              assertThat(invitation.projectTitle()).isEqualTo("Invitations test");
              assertThat(invitation.courseCode()).isEqualTo("INV101");
              assertThat(invitation.invitedByUsername()).isEqualTo("invite_test_owner");
              assertThat(invitation.role()).isEqualTo(ProjectMemberRole.MEMBER);
            });
    assertThat(service.listPendingInvitations(ownerId)).isEmpty();
  }

  @Test
  void acceptsInvitationAndGrantsMembershipWithTheInvitedRole() {
    inviteRecipient(ProjectMemberRole.OWNER);

    service.acceptInvitation(projectId, inviteeId);

    ProjectMember accepted =
        members.findByIdProjectIdAndIdUserId(projectId, inviteeId).orElseThrow();
    assertThat(accepted.getStatus()).isEqualTo(ProjectMemberStatus.ACCEPTED);
    assertThat(accepted.getRole()).isEqualTo(ProjectMemberRole.OWNER);
    assertThat(accepted.getJoinedAt()).isNotNull();
    assertThat(service.listPendingInvitations(inviteeId)).isEmpty();
    assertThat(projects.findAllByAcceptedMember(inviteeId))
        .extracting(Project::getId)
        .containsExactly(projectId);

    assertInvitationNotFound(() -> service.acceptInvitation(projectId, inviteeId));
    assertInvitationNotFound(() -> service.declineInvitation(projectId, inviteeId));
    assertThat(members.findByIdProjectIdAndIdUserId(projectId, inviteeId)).isPresent();
  }

  @Test
  void declinesInvitationWithoutGrantingAccess() {
    inviteRecipient(ProjectMemberRole.MEMBER);

    service.declineInvitation(projectId, inviteeId);

    assertThat(members.findByIdProjectIdAndIdUserId(projectId, inviteeId)).isEmpty();
    assertThat(service.listPendingInvitations(inviteeId)).isEmpty();
    assertThat(projects.findAllByAcceptedMember(inviteeId)).isEmpty();
    assertInvitationNotFound(() -> service.declineInvitation(projectId, inviteeId));
  }

  @Test
  void cannotRespondToAnotherUsersInvitation() {
    inviteRecipient(ProjectMemberRole.MEMBER);
    UUID unrelatedUser = createUser("invite_test_unrelated");

    assertInvitationNotFound(() -> service.acceptInvitation(projectId, unrelatedUser));
    assertInvitationNotFound(() -> service.declineInvitation(projectId, unrelatedUser));

    assertThat(service.listPendingInvitations(inviteeId)).hasSize(1);
  }

  private void inviteRecipient(ProjectMemberRole role) {
    service.invite(
        projectId, ownerId, new InviteProjectMemberRequest("invite_test_recipient", role));
  }

  private static void assertInvitationNotFound(Runnable action) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(
            InvitationException.class,
            exception -> {
              assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
              assertThat(exception.getCode()).isEqualTo("INVITATION_NOT_FOUND");
            });
  }

  @Test
  void ownerCanRemoveAnAcceptedMemberAndCancelAPendingOwnerInvite() {
    addMembership(inviteeId, ProjectMemberRole.MEMBER, ProjectMemberStatus.ACCEPTED);
    service.removeMember(projectId, ownerId, inviteeId);
    assertThat(projects.findAllByAcceptedMember(inviteeId)).isEmpty();

    inviteRecipient(ProjectMemberRole.OWNER);
    service.removeMember(projectId, ownerId, inviteeId);
    assertThat(service.listPendingInvitations(inviteeId)).isEmpty();
    assertThat(members.findByIdProjectIdAndIdUserId(projectId, inviteeId)).isEmpty();
  }

  @Test
  void acceptedMemberCanLeaveButCannotRemoveAnotherMember() {
    UUID otherMemberId = createUser("removal_other_member");
    addMembership(inviteeId, ProjectMemberRole.MEMBER, ProjectMemberStatus.ACCEPTED);
    addMembership(otherMemberId, ProjectMemberRole.MEMBER, ProjectMemberStatus.ACCEPTED);

    assertRemovalStatus(
        () -> service.removeMember(projectId, inviteeId, otherMemberId), HttpStatus.FORBIDDEN);
    service.removeMember(projectId, inviteeId, inviteeId);

    assertThat(members.findByIdProjectIdAndIdUserId(projectId, otherMemberId)).isPresent();
    assertThat(members.findByIdProjectIdAndIdUserId(projectId, inviteeId)).isEmpty();
  }

  @Test
  void pendingOwnerCannotRemoveMembersOrLeaveAsAnAcceptedMember() {
    inviteRecipient(ProjectMemberRole.OWNER);

    assertRemovalStatus(
        () -> service.removeMember(projectId, inviteeId, ownerId), HttpStatus.FORBIDDEN);
    assertRemovalStatus(
        () -> service.removeMember(projectId, inviteeId, inviteeId), HttpStatus.FORBIDDEN);
    assertThat(service.listPendingInvitations(inviteeId)).hasSize(1);
  }

  @Test
  void lastOwnerCannotLeaveUntilAnotherOwnerAccepts() {
    inviteRecipient(ProjectMemberRole.OWNER);
    assertRemovalStatus(
        () -> service.removeMember(projectId, ownerId, ownerId), HttpStatus.CONFLICT);

    service.acceptInvitation(projectId, inviteeId);
    service.removeMember(projectId, ownerId, ownerId);

    assertThat(members.findByIdProjectIdAndIdUserId(projectId, ownerId)).isEmpty();
    assertRemovalStatus(
        () -> service.removeMember(projectId, inviteeId, inviteeId), HttpStatus.CONFLICT);
    assertThat(members.findByIdProjectIdAndIdUserId(projectId, inviteeId)).isPresent();
  }

  private static void assertRemovalStatus(Runnable action, HttpStatus status) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            exception -> assertThat(exception.getStatusCode()).isEqualTo(status));
  }

  @Test
  void rejectsAcceptedNonOwnersAndPendingOwners() {
    UUID pendingOwnerId = createUser("invite_test_pending_owner");
    addMembership(inviteeId, ProjectMemberRole.MEMBER, ProjectMemberStatus.ACCEPTED);
    addMembership(pendingOwnerId, ProjectMemberRole.OWNER, ProjectMemberStatus.PENDING);
    var request =
        new InviteProjectMemberRequest("no_such_invite_test_user", ProjectMemberRole.MEMBER);

    for (UUID inviter : new UUID[] {inviteeId, pendingOwnerId}) {
      assertThatThrownBy(() -> service.invite(projectId, inviter, request))
          .isInstanceOfSatisfying(
              ResponseStatusException.class,
              exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    }
  }

  private UUID createUser(String username) {
    String email = username + "@example.edu";
    return users.save(new ApplicationUserEntity(email, email, username)).getId();
  }

  private void addMembership(UUID userId, ProjectMemberRole role, ProjectMemberStatus status) {
    Instant joinedAt = status == ProjectMemberStatus.ACCEPTED ? Instant.now() : null;
    members.saveAndFlush(
        new ProjectMember(new ProjectMemberId(projectId, userId), role, status, joinedAt));
  }
}
