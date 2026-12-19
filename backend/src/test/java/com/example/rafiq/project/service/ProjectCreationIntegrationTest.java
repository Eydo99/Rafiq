package com.example.rafiq.project.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.project.dto.ProjectSummary;
import com.example.rafiq.project.entity.Project;
import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.enums.ProjectStatus;
import com.example.rafiq.project.event.ProjectEvents;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.storage.ProjectDocStorage;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
  ProjectService.class,
  ProjectAccessService.class,
  ProjectDocStorage.class,
  ProjectEvents.class
})
class ProjectCreationIntegrationTest {

  @Autowired private ProjectService service;
  @Autowired private ApplicationUserRepository users;
  @Autowired private EntityManager entityManager;
  @MockitoSpyBean private ProjectMemberRepository members;

  @Test
  void createsPersonalProjectWithAcceptedOwnerAndShowsItInTheListing() {
    UUID creatorId = createUser("personal_project_creator");

    Project project = service.createProject(creatorId, "Personal project", null, null, null);
    entityManager.flush();
    entityManager.clear();

    ProjectMember owner =
        members.findByIdProjectIdAndIdUserId(project.getId(), creatorId).orElseThrow();
    assertThat(owner.getRole()).isEqualTo(ProjectMemberRole.OWNER);
    assertThat(owner.getStatus()).isEqualTo(ProjectMemberStatus.ACCEPTED);
    assertThat(owner.getJoinedAt()).isNotNull();
    assertThat(service.listProjects(creatorId, null, null, true, null, Sort.unsorted()))
        .extracting(ProjectSummary::id)
        .containsExactly(project.getId());
    assertThat(project.getCreatedBy()).isEqualTo(creatorId);
    assertThat(project.getStatus()).isEqualTo(ProjectStatus.ACTIVE);
  }

  @Test
  void createsProjectWithItsCourseAndDeadline() {
    UUID creatorId = createUser("course_project_creator");
    UUID courseId = UUID.randomUUID();
    entityManager
        .createNativeQuery("insert into course (id, name) values (:id, :name)")
        .setParameter("id", courseId)
        .setParameter("name", "Project creation course")
        .executeUpdate();
    Instant dueDate = Instant.parse("2027-01-15T12:00:00Z");

    Project project =
        service.createProject(creatorId, "Course project", "Group assignment", courseId, dueDate);
    entityManager.flush();
    entityManager.clear();

    assertThat(service.listProjects(creatorId, null, courseId, false, null, Sort.unsorted()))
        .singleElement()
        .satisfies(
            summary -> {
              assertThat(summary.id()).isEqualTo(project.getId());
              assertThat(summary.courseId()).isEqualTo(courseId);
              assertThat(summary.description()).isEqualTo("Group assignment");
              assertThat(summary.dueDate()).isEqualTo(dueDate);
            });
  }

  @Test
  void rejectsAnUnknownCourse() {
    UUID creatorId = createUser("unknown_course_creator");

    assertThatThrownBy(
            () ->
                service.createProject(
                    creatorId, "Unknown course project", null, UUID.randomUUID(), null))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void rollsBackProjectWhenSavingOwnerFails() {
    UUID creatorId = createUser("rollback_" + UUID.randomUUID().toString().substring(0, 12));
    String title = "Rollback project " + UUID.randomUUID();
    doThrow(new DataIntegrityViolationException("Owner membership insert failed"))
        .when(members)
        .save(any(ProjectMember.class));

    try {
      assertThatThrownBy(() -> service.createProject(creatorId, title, null, null, null))
          .isInstanceOf(DataIntegrityViolationException.class)
          .hasMessageContaining("Owner membership insert failed");

      Long savedProjects =
          entityManager
              .createQuery("select count(p) from Project p where p.title = :title", Long.class)
              .setParameter("title", title)
              .getSingleResult();
      assertThat(savedProjects).isZero();
    } finally {
      users.deleteById(creatorId);
    }
  }

  private UUID createUser(String username) {
    String email = username + "@example.edu";
    return users.save(new ApplicationUserEntity(email, email, username)).getId();
  }
}
