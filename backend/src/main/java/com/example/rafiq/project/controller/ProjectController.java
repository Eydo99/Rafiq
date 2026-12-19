package com.example.rafiq.project.controller;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.project.dto.CreateProjectRequest;
import com.example.rafiq.project.dto.ProjectDetail;
import com.example.rafiq.project.dto.ProjectSummary;
import com.example.rafiq.project.dto.ProjectSummary.Collaborator;
import com.example.rafiq.project.dto.UpdateProjectRequest;
import com.example.rafiq.project.entity.Project;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectStatus;
import com.example.rafiq.project.service.ProjectService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Order;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/projects")
public class ProjectController {

  private final ProjectService service;

  public ProjectController(ProjectService service) {
    this.service = service;
  }

  @GetMapping("/{projectId}")
  public ResponseEntity<ProjectDetail> getProject(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID projectId) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore().cachePrivate())
        .body(service.getProject(projectId, userId(account)));
  }

  @PatchMapping("/{projectId}")
  public ResponseEntity<ProjectDetail> updateProject(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID projectId,
      @Valid @RequestBody UpdateProjectRequest request) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore().cachePrivate())
        .body(service.updateProject(projectId, userId(account), request));
  }

  @DeleteMapping("/{projectId}")
  public ResponseEntity<Void> deleteProject(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID projectId) {
    service.deleteProject(projectId, userId(account));
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore().cachePrivate()).build();
  }

  private static UUID userId(AuthenticatedAccount account) {
    if (account == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }
    return account.getUserId();
  }

  @PostMapping
  public ResponseEntity<ProjectSummary> createProject(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @Valid @RequestBody CreateProjectRequest request) {

    // account not provided
    if (account == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }

    // create a project using the data passed in the request dto
    Project project =
        service.createProject(
            account.getUserId(),
            request.title(),
            request.description(),
            request.courseId(),
            request.dueDate());

    // Build a summary for that project to be displayed by the card with no tasks,docs or
    // collaborators
    ProjectSummary summary =
        new ProjectSummary(
            project.getId(),
            project.getTitle(),
            project.getDescription(),
            project.getCourseId(),
            project.getStatus(),
            project.getDueDate(),
            0,
            0,
            0,
            List.of(
                new Collaborator(
                    account.getUserId(), account.getUsername(), ProjectMemberRole.OWNER)));

    // return the project summary
    return ResponseEntity.status(HttpStatus.CREATED)
        .cacheControl(CacheControl.noStore().cachePrivate())
        .body(summary);
  }

  @GetMapping
  public ResponseEntity<List<ProjectSummary>> listProjects(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String search,
      @RequestParam(required = false) UUID courseId,
      @RequestParam(defaultValue = "false") boolean personalOnly,
      @RequestParam(required = false) ProjectStatus status,
      @RequestParam(defaultValue = "recent") String sort) {

    // no account was passed
    if (account == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }

    // know the sorting order
    Order order =
        switch (sort) {
          case "recent" -> Order.desc("updatedAt");
          case "title" -> Order.asc("title").ignoreCase();
          case "dueDate" -> Order.asc("dueDate");
          default ->
              throw new ResponseStatusException(
                  HttpStatus.BAD_REQUEST, "sort must be recent, title, or dueDate");
        };

    // get the projects
    List<ProjectSummary> summaries =
        service.listProjects(
            account.getUserId(),
            search == null ? null : search.strip(),
            courseId,
            personalOnly,
            status,
            Sort.by(order, Order.asc("id")));
    return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate()).body(summaries);
  }
}
