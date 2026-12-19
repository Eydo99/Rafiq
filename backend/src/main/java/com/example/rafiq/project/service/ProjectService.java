package com.example.rafiq.project.service;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toMap;

import com.example.rafiq.project.dto.ProjectDetail;
import com.example.rafiq.project.dto.ProjectSummary;
import com.example.rafiq.project.dto.ProjectSummary.Collaborator;
import com.example.rafiq.project.dto.UpdateProjectRequest;
import com.example.rafiq.project.entity.Project;
import com.example.rafiq.project.entity.ProjectDoc;
import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.entity.ProjectMemberId;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.enums.ProjectStatus;
import com.example.rafiq.project.event.ProjectEvents;
import com.example.rafiq.project.exception.ProjectServiceException;
import com.example.rafiq.project.repository.ProjectDocRepository;
import com.example.rafiq.project.repository.ProjectDocRepository.DocCount;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.repository.ProjectMemberRepository.AcceptedCollaborator;
import com.example.rafiq.project.repository.ProjectRepository;
import com.example.rafiq.project.repository.ProjectTaskRepository;
import com.example.rafiq.project.repository.ProjectTaskRepository.TaskCounts;
import com.example.rafiq.project.storage.ProjectDocStorage;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
  private final ProjectAccessService accessService;
  private final ProjectDocStorage docStorage;
  private final ProjectEvents events;

  public ProjectService(
      ProjectRepository projects,
      ProjectTaskRepository taskRepo,
      ProjectDocRepository docs,
      ProjectMemberRepository members,
      ProjectAccessService accessService,
      ProjectDocStorage docStorage,
      ProjectEvents events) {
    this.projectRepo = projects;
    this.taskRepo = taskRepo;
    this.docRepo = docs;
    this.memberRepo = members;
    this.accessService = accessService;
    this.docStorage = docStorage;
    this.events = events;
  }

  // get the project details
  @Transactional(readOnly = true)
  public ProjectDetail getProject(UUID projectId, UUID userId) {

    // get the member requesting the details
    ProjectMember viewer = accessService.requireMember(projectId, userId);

    // get the project that the member is requesting
    Project project =
        projectRepo.findById(projectId).orElseThrow(ProjectServiceException::projectNotFound);

    // return the details of the project
    return detail(project, viewer.getRole());
  }

  @Transactional
  public ProjectDetail updateProject(UUID projectId, UUID userId, UpdateProjectRequest request) {

    // get the project from the db
    Project project =
        projectRepo.findForUpdate(projectId).orElseThrow(ProjectServiceException::projectNotFound);

    // check that the member requesting the update is an owner
    accessService.requireOwner(projectId, userId);

    // change the title if required
    if (request.title() != null) project.setTitle(request.title());

    // change the description if required
    if (request.hasDescription()) project.setDescription(request.description());

    // change the course if required
    if (request.hasCourseId()) {

      // make sure that the course exists first
      requireExistingCourse(request.courseId());
      project.setCourseId(request.courseId());
    }

    // change the project status if required
    if (request.status() != null) project.setStatus(request.status());

    // change the due date if required
    if (request.hasDueDate()) project.setDueDate(request.dueDate());

    events.projectChanged(projectId);
    if (request.title() != null || request.hasCourseId()) {
      events.pendingInvitationsChanged(projectId);
    }

    // return the new details
    return detail(project, ProjectMemberRole.OWNER);
  }

  @Transactional
  public void deleteProject(UUID projectId, UUID userId) {

    // get the project to be deleted
    Project project =
        projectRepo.findForUpdate(projectId).orElseThrow(ProjectServiceException::projectNotFound);

    // check that the requester is an owner
    accessService.requireOwner(projectId, userId);

    // delete all the docs attached to the project
    docRepo.findByProjectId(projectId).stream()
        .map(ProjectDoc::getFilePath)
        .filter(Objects::nonNull)
        .filter(path -> !path.isBlank())
        .forEach(docStorage::deleteAfterCommit);

    events.projectDeleted(projectId);

    // delete the project itself
    projectRepo.delete(project);
  }

  // method that returns the details of a specific project according to the role of the viewer
  private ProjectDetail detail(Project project, ProjectMemberRole viewerRole) {

    // get the course code if exists
    String courseCode =
        project.getCourseId() == null
            ? null
            : projectRepo.findCourseCode(project.getCourseId()).orElse(null);

    // get the members in the project including pending invitations if the viewer was the owner
    List<ProjectDetail.Member> members =
        memberRepo
            .findProjectMemberDetails(project.getId(), viewerRole == ProjectMemberRole.OWNER)
            .stream()
            .map(
                member ->
                    new ProjectDetail.Member(
                        member.getUserId(),
                        member.getUsername(),
                        member.getRole(),
                        member.getStatus()))
            .toList();

    return new ProjectDetail(
        project.getId(),
        project.getTitle(),
        project.getDescription(),
        project.getCourseId(),
        courseCode,
        project.getStatus(),
        project.getDueDate(),
        viewerRole,
        members);
  }

  private void requireExistingCourse(UUID courseId) {
    if (courseId != null && !projectRepo.courseExists(courseId)) {
      throw ProjectServiceException.courseNotFound();
    }
  }

  // create a project for a user
  @Transactional
  public Project createProject(
      UUID creatorId, String title, String description, UUID courseId, Instant dueDate) {

    // if project will be linked with a course check that the course exists
    requireExistingCourse(courseId);

    // create a project entity with its attributes
    Project project = new Project(title, description, courseId, dueDate, creatorId);

    // save the project in the database
    Project savedProject = projectRepo.save(project);

    // create an owner entity with its attributes
    ProjectMember owner =
        new ProjectMember(
            new ProjectMemberId(savedProject.getId(), creatorId),
            ProjectMemberRole.OWNER,
            ProjectMemberStatus.ACCEPTED,
            Instant.now());

    // save the owner in the database
    memberRepo.save(owner);
    events.projectChanged(savedProject.getId(), creatorId);

    // return the created object
    return savedProject;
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
