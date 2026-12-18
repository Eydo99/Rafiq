package com.example.rafiq.project.controller;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.project.dto.ProjectSummary;
import com.example.rafiq.project.enums.ProjectStatus;
import com.example.rafiq.project.service.ProjectService;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Order;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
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
