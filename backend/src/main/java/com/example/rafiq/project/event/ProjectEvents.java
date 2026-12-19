package com.example.rafiq.project.event;

import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class ProjectEvents {

  public static final String QUEUE = "/queue/project-events";

  public enum Type {
    INVITATIONS_CHANGED,
    PROJECT_CHANGED,
    TASKS_CHANGED
  }

  public record Notice(Type type, UUID projectId) {}

  public record Delivery(Set<UUID> recipients, Notice notice) {}

  private final ProjectMemberRepository members;
  private final ApplicationEventPublisher publisher;

  public ProjectEvents(ProjectMemberRepository members, ApplicationEventPublisher publisher) {
    this.members = members;
    this.publisher = publisher;
  }

  public void invitationsChanged(UUID userId) {
    publish(Set.of(userId), new Notice(Type.INVITATIONS_CHANGED, null));
  }

  public void projectChanged(UUID projectId) {
    projectChanged(projectId, null);
  }

  public void pendingInvitationsChanged(UUID projectId) {
    Set<UUID> recipients = new HashSet<>();
    for (ProjectMember member :
        members.findByIdProjectIdAndStatus(projectId, ProjectMemberStatus.PENDING)) {
      recipients.add(member.getId().getUserId());
    }
    publish(recipients, new Notice(Type.INVITATIONS_CHANGED, null));
  }

  public void projectChanged(UUID projectId, UUID affectedUserId) {
    Set<UUID> recipients = new HashSet<>();
    for (ProjectMember member :
        members.findByIdProjectIdAndStatus(projectId, ProjectMemberStatus.ACCEPTED)) {
      recipients.add(member.getId().getUserId());
    }
    if (affectedUserId != null) recipients.add(affectedUserId);
    publish(recipients, new Notice(Type.PROJECT_CHANGED, projectId));
  }

  public void tasksChanged(UUID projectId, UUID actorUserId) {
    Set<UUID> recipients = new HashSet<>();
    for (ProjectMember member :
        members.findByIdProjectIdAndStatus(projectId, ProjectMemberStatus.ACCEPTED)) {
      UUID memberUserId = member.getId().getUserId();
      if (actorUserId == null || !actorUserId.equals(memberUserId)) {
        recipients.add(memberUserId);
      }
    }
    publish(recipients, new Notice(Type.TASKS_CHANGED, projectId));
  }

  public void projectDeleted(UUID projectId) {
    Set<UUID> collaborators = new HashSet<>();
    Set<UUID> invitees = new HashSet<>();
    for (ProjectMember member : members.findByIdProjectId(projectId)) {
      Set<UUID> recipients =
          member.getStatus() == ProjectMemberStatus.ACCEPTED ? collaborators : invitees;
      recipients.add(member.getId().getUserId());
    }
    publish(collaborators, new Notice(Type.PROJECT_CHANGED, projectId));
    publish(invitees, new Notice(Type.INVITATIONS_CHANGED, null));
  }

  private void publish(Set<UUID> recipients, Notice notice) {
    if (!recipients.isEmpty()) publisher.publishEvent(new Delivery(Set.copyOf(recipients), notice));
  }
}
