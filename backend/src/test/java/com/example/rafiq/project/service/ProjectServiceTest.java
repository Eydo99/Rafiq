package com.example.rafiq.project.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.rafiq.project.dto.ProjectSummary;
import com.example.rafiq.project.dto.ProjectSummary.Collaborator;
import com.example.rafiq.project.entity.Project;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectStatus;
import com.example.rafiq.project.repository.ProjectDocRepository;
import com.example.rafiq.project.repository.ProjectDocRepository.DocCount;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.repository.ProjectMemberRepository.AcceptedCollaborator;
import com.example.rafiq.project.repository.ProjectRepository;
import com.example.rafiq.project.repository.ProjectTaskRepository;
import com.example.rafiq.project.repository.ProjectTaskRepository.TaskCounts;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

  @Mock private ProjectRepository projects;
  @Mock private ProjectTaskRepository tasks;
  @Mock private ProjectDocRepository docs;
  @Mock private ProjectMemberRepository members;
  @Mock private TaskCounts taskCounts;
  @Mock private DocCount docCount;
  @Mock private AcceptedCollaborator collaborator;
  @InjectMocks private ProjectService service;

  @Test
  void buildsSummariesInRepositoryOrderUsingBatchedProjectIds() {
    UUID userId = UUID.randomUUID();
    UUID courseId = UUID.randomUUID();
    Project first = new Project();
    first.setId(UUID.randomUUID());
    Project second = new Project();
    second.setId(UUID.randomUUID());
    Sort sort = Sort.by("title");
    List<UUID> projectIds = List.of(first.getId(), second.getId());

    when(projects.findAllByAcceptedMember(
            userId, "design", courseId, false, ProjectStatus.ACTIVE, sort))
        .thenReturn(List.of(first, second));
    when(tasks.findTaskCounts(projectIds)).thenReturn(List.of(taskCounts));
    when(taskCounts.getProjectId()).thenReturn(second.getId());
    when(taskCounts.getTotalTasks()).thenReturn(4L);
    when(taskCounts.getDoneTasks()).thenReturn(2L);
    when(docs.findDocCounts(projectIds)).thenReturn(List.of(docCount));
    when(docCount.getProjectId()).thenReturn(second.getId());
    when(docCount.getDocCount()).thenReturn(3L);
    when(members.findAcceptedCollaborators(projectIds)).thenReturn(List.of(collaborator));
    when(collaborator.getProjectId()).thenReturn(second.getId());
    when(collaborator.getUserId()).thenReturn(userId);
    when(collaborator.getUsername()).thenReturn("student");
    when(collaborator.getRole()).thenReturn(ProjectMemberRole.OWNER);

    List<ProjectSummary> results =
        service.listProjects(userId, "design", courseId, false, ProjectStatus.ACTIVE, sort);

    assertThat(results)
        .extracting(ProjectSummary::id)
        .containsExactly(first.getId(), second.getId());
    assertThat(results.get(0).totalTasks()).isZero();
    assertThat(results.get(0).doneTasks()).isZero();
    assertThat(results.get(0).docCount()).isZero();
    assertThat(results.get(0).collaborators()).isEmpty();
    assertThat(results.get(1).totalTasks()).isEqualTo(4);
    assertThat(results.get(1).doneTasks()).isEqualTo(2);
    assertThat(results.get(1).docCount()).isEqualTo(3);
    assertThat(results.get(1).collaborators())
        .containsExactly(new Collaborator(userId, "student", ProjectMemberRole.OWNER));
  }

  @Test
  void skipsSummaryQueriesWhenNoProjectsAreVisible() {
    UUID userId = UUID.randomUUID();
    Sort sort = Sort.unsorted();
    when(projects.findAllByAcceptedMember(userId, null, null, false, null, sort))
        .thenReturn(List.of());

    assertThat(service.listProjects(userId, null, null, false, null, sort)).isEmpty();
    verifyNoInteractions(tasks, docs, members);
  }
}
