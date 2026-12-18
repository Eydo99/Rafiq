package com.example.rafiq.project.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.project.entity.Project;
import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.entity.ProjectMemberId;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.enums.ProjectStatus;
import jakarta.persistence.EntityManager;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.Sort;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ProjectRepositoryTest {

  @Autowired private ProjectRepository projects;
  @Autowired private ProjectMemberRepository memberships;
  @Autowired private ApplicationUserRepository users;
  @Autowired private EntityManager entityManager;

  @Test
  void listsOnlyProjectsWithAnAcceptedMembershipForTheUser() {
    UUID acceptedUser = createUser("project_accepted");
    UUID invitedUser = createUser("project_invited");
    UUID unrelatedUser = createUser("project_unrelated");
    UUID sharedProject = createProject("Shared project");
    UUID otherProject = createProject("Other project");
    addMembership(sharedProject, acceptedUser, ProjectMemberStatus.ACCEPTED);
    addMembership(sharedProject, invitedUser, ProjectMemberStatus.PENDING);
    addMembership(otherProject, invitedUser, ProjectMemberStatus.ACCEPTED);

    assertThat(projects.findAllByAcceptedMember(acceptedUser))
        .extracting(Project::getId)
        .containsExactly(sharedProject);
    assertThat(projects.findAllByAcceptedMember(invitedUser))
        .extracting(Project::getId)
        .containsExactly(otherProject);
    assertThat(projects.findAllByAcceptedMember(unrelatedUser)).isEmpty();
  }

  @Test
  void filtersAndSortsOnlyProjectsWithAnAcceptedMembership() {
    UUID user = createUser("project_filters");
    UUID course = UUID.randomUUID();
    entityManager
        .createNativeQuery("insert into course (id, name) values (:id, :name)")
        .setParameter("id", course)
        .setParameter("name", "Project filters course")
        .executeUpdate();

    UUID personal = createProject("Alpha design");
    UUID courseProject = createProject("Beta design", course, ProjectStatus.ACTIVE);
    UUID completed = createProject("Gamma design", course, ProjectStatus.COMPLETED);
    UUID otherTitle = createProject("Delta research", course, ProjectStatus.ACTIVE);
    UUID pending = createProject("Hidden design", course, ProjectStatus.ACTIVE);
    addMembership(personal, user, ProjectMemberStatus.ACCEPTED);
    addMembership(courseProject, user, ProjectMemberStatus.ACCEPTED);
    addMembership(completed, user, ProjectMemberStatus.ACCEPTED);
    addMembership(otherTitle, user, ProjectMemberStatus.ACCEPTED);
    addMembership(pending, user, ProjectMemberStatus.PENDING);

    Sort byTitleDescending = Sort.by(Sort.Direction.DESC, "title");
    assertThat(
            projects.findAllByAcceptedMember(
                user, "DESIGN", null, false, ProjectStatus.ACTIVE, byTitleDescending))
        .extracting(Project::getId)
        .containsExactly(courseProject, personal);
    assertThat(
            projects.findAllByAcceptedMember(
                user, "design", course, false, null, byTitleDescending))
        .extracting(Project::getId)
        .containsExactly(completed, courseProject);
    assertThat(projects.findAllByAcceptedMember(user, null, null, true, null, Sort.unsorted()))
        .extracting(Project::getId)
        .containsExactly(personal);
    assertThat(projects.findAllByAcceptedMember(user, null, course, true, null, Sort.unsorted()))
        .isEmpty();
  }

  private UUID createUser(String username) {
    String email = username + "@example.edu";
    return users.save(new ApplicationUserEntity(email, email, username)).getId();
  }

  private UUID createProject(String title) {
    return createProject(title, null, ProjectStatus.ACTIVE);
  }

  private UUID createProject(String title, UUID courseId, ProjectStatus status) {
    Project project = new Project();
    project.setTitle(title);
    project.setCourseId(courseId);
    project.setStatus(status);
    return projects.save(project).getId();
  }

  private void addMembership(UUID projectId, UUID userId, ProjectMemberStatus status) {
    ProjectMember member = new ProjectMember();
    member.setId(new ProjectMemberId(projectId, userId));
    member.setRole(ProjectMemberRole.MEMBER);
    member.setStatus(status);
    memberships.save(member);
  }
}
