package com.example.rafiq.project.service;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toMap;

import com.example.rafiq.project.dto.ProjectSummary;
import com.example.rafiq.project.dto.ProjectSummary.Collaborator;
import com.example.rafiq.project.entity.Project;
import com.example.rafiq.project.enums.ProjectStatus;
import com.example.rafiq.project.repository.ProjectDocRepository;
import com.example.rafiq.project.repository.ProjectDocRepository.DocCount;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.repository.ProjectMemberRepository.AcceptedCollaborator;
import com.example.rafiq.project.repository.ProjectRepository;
import com.example.rafiq.project.repository.ProjectTaskRepository;
import com.example.rafiq.project.repository.ProjectTaskRepository.TaskCounts;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

  private final ProjectRepository projectRepo;
  private final ProjectTaskRepository taskRepo;
  private final ProjectDocRepository docRepo;
  private final ProjectMemberRepository memberRepo;

  public ProjectService(
      ProjectRepository projects,
      ProjectTaskRepository taskRepo,
      ProjectDocRepository docs,
      ProjectMemberRepository members) {
    this.projectRepo = projects;
    this.taskRepo = taskRepo;
    this.docRepo = docs;
    this.memberRepo = members;
  }

  // list all projects for a user
  @Transactional(readOnly = true)
  public List<ProjectSummary> listProjects(
      UUID userId,
      String search,
      UUID courseId,
      boolean personalOnly,
      ProjectStatus status,
      Sort sort) {

    // get all projects that are visible to that userID after applying all the filters and sorting
    List<Project> visibleProjects =
        projectRepo.findAllByAcceptedMember(userId, search, courseId, personalOnly, status, sort);

    // no projects for that user
    if (visibleProjects.isEmpty()) {
      return List.of();
    }

    // get the ids of all returned projects
    List<UUID> projectIds = visibleProjects.stream().map(Project::getId).toList();

    // dict that contains the projectId and the information about tasks for that project
    Map<UUID, TaskCounts> taskCounts =
        taskRepo.findTaskCounts(projectIds).stream()
            .collect(toMap(TaskCounts::getProjectId, Function.identity()));

    // dict that contains the projectId and the docCOunts for that project
    Map<UUID, Long> docCounts =
        docRepo.findDocCounts(projectIds).stream()
            .collect(toMap(DocCount::getProjectId, DocCount::getDocCount));

    // dict that contains the projectId and the collaborators in that project
    Map<UUID, List<Collaborator>> collaborators =
        memberRepo.findAcceptedCollaborators(projectIds).stream()
            .collect(
                groupingBy(
                    AcceptedCollaborator::getProjectId,
                    mapping(
                        member ->
                            new Collaborator(
                                member.getUserId(), member.getUsername(), member.getRole()),
                        toList())));

    return visibleProjects.stream()
        .map(
            project -> {
              UUID id = project.getId();
              TaskCounts counts = taskCounts.get(id);
              return new ProjectSummary(
                  id,
                  project.getTitle(),
                  project.getDescription(),
                  project.getCourseId(),
                  project.getStatus(),
                  project.getDueDate(),
                  counts == null ? 0 : counts.getTotalTasks(),
                  counts == null ? 0 : counts.getDoneTasks(),
                  docCounts.getOrDefault(id, 0L),
                  collaborators.getOrDefault(id, List.of()));
            })
        .toList();
  }
}
