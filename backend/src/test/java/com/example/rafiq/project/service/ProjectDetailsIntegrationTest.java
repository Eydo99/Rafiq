package com.example.rafiq.project.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.project.dto.ProjectDetail;
import com.example.rafiq.project.dto.UpdateProjectRequest;
import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.entity.ProjectMemberId;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.enums.ProjectStatus;
import com.example.rafiq.project.event.ProjectEvents;
import com.example.rafiq.project.repository.ProjectDocRepository;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.repository.ProjectRepository;
import com.example.rafiq.project.storage.ProjectDocStorage;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ProjectService.class, ProjectAccessService.class, ProjectEvents.class})
class ProjectDetailsIntegrationTest {

  @Autowired private ProjectService service;
  @Autowired private ApplicationUserRepository users;
  @Autowired private ProjectRepository projects;
  @Autowired private ProjectMemberRepository members;
  @Autowired private ProjectDocRepository docs;
  @Autowired private EntityManager entityManager;
  @MockitoBean private ProjectDocStorage storage;

  private UUID ownerId;
  private UUID memberId;
  private UUID pendingId;
  private UUID projectId;

  @BeforeEach
  void setUp() {
    ownerId = createUser("details_owner");
    memberId = createUser("details_member");
    pendingId = createUser("details_pending");
    projectId =
        service
            .createProject(
                ownerId,
                "Project details test",
                "Original description",
                null,
                Instant.now().plus(2, ChronoUnit.DAYS))
            .getId();
    members.save(
        new ProjectMember(
            new ProjectMemberId(projectId, memberId),
            ProjectMemberRole.MEMBER,
            ProjectMemberStatus.ACCEPTED,
            Instant.now()));
    members.save(
        new ProjectMember(
            new ProjectMemberId(projectId, pendingId),
            ProjectMemberRole.OWNER,
            ProjectMemberStatus.PENDING,
            null));
    entityManager.flush();
  }

  @Test
  void onlyAcceptedOwnersSeePendingInvitations() {
    assertThat(service.getProject(projectId, ownerId).members())
        .extracting(ProjectDetail.Member::userId)
        .containsExactlyInAnyOrder(ownerId, memberId, pendingId);
    assertThat(service.getProject(projectId, memberId).members())
        .extracting(ProjectDetail.Member::userId)
        .containsExactlyInAnyOrder(ownerId, memberId);
    assertForbidden(() -> service.getProject(projectId, pendingId));
  }

  @Test
  void ownerCanPatchFieldsAndClearDeadlineWhileKeepingOmittedFields() {
    UpdateProjectRequest request = new UpdateProjectRequest();
    request.setTitle("  Renamed project  ");
    request.setStatus(ProjectStatus.COMPLETED);
    request.setDueDate(null);

    service.updateProject(projectId, ownerId, request);
    entityManager.flush();
    entityManager.clear();

    ProjectDetail detail = service.getProject(projectId, ownerId);
    assertThat(detail.title()).isEqualTo("Renamed project");
    assertThat(detail.description()).isEqualTo("Original description");
    assertThat(detail.status()).isEqualTo(ProjectStatus.COMPLETED);
    assertThat(detail.dueDate()).isNull();
  }

  @Test
  void onlyAcceptedOwnersCanUpdateOrDelete() {
    UpdateProjectRequest request = new UpdateProjectRequest();
    request.setTitle("Forbidden change");

    assertForbidden(() -> service.updateProject(projectId, memberId, request));
    assertForbidden(() -> service.deleteProject(projectId, pendingId));
    assertThat(service.getProject(projectId, ownerId).title()).isEqualTo("Project details test");
  }

  @Test
  void deletionCascadesAndSchedulesStoredFileCleanup() {
    String filePath = projectId + "/file.pdf";
    entityManager
        .createNativeQuery(
            """
            insert into project_doc (project_id, title, doc_type, file_path)
            values (:projectId, 'Uploaded file', 'PDF', :filePath)
            """)
        .setParameter("projectId", projectId)
        .setParameter("filePath", filePath)
        .executeUpdate();

    service.deleteProject(projectId, ownerId);
    entityManager.flush();
    entityManager.clear();

    assertThat(projects.existsById(projectId)).isFalse();
    assertThat(members.findByIdProjectId(projectId)).isEmpty();
    assertThat(docs.findByProjectId(projectId)).isEmpty();
    verify(storage).deleteAfterCommit(filePath);
  }

  private UUID createUser(String username) {
    String email = username + "@example.edu";
    return users.save(new ApplicationUserEntity(email, email, username)).getId();
  }

  private static void assertForbidden(Runnable action) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
  }
}
