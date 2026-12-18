package com.example.rafiq.project.controller;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.project.dto.AttachProjectLinkRequest;
import com.example.rafiq.project.dto.ProjectDocResponse;
import com.example.rafiq.project.enums.ProjectDocTag;
import com.example.rafiq.project.service.ProjectDocService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/docs")
public class ProjectDocController {
  private final ProjectDocService service;

  public ProjectDocController(ProjectDocService service) {
    this.service = service;
  }

  @GetMapping
  public List<ProjectDocResponse> list(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID projectId,
      @RequestParam(required = false) ProjectDocTag tag) {
    return service.list(projectId, userId(account), tag);
  }

  @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ProjectDocResponse> upload(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID projectId,
      @RequestParam("file") MultipartFile file,
      @RequestParam(required = false) String title,
      @RequestParam(required = false) ProjectDocTag tag) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(service.upload(projectId, userId(account), title, tag, file));
  }

  @PostMapping(value = "/link", consumes = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<ProjectDocResponse> attachLink(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID projectId,
      @RequestBody AttachProjectLinkRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(service.attachLink(projectId, userId(account), request));
  }

  @GetMapping("/{docId}/download")
  public ResponseEntity<Resource> download(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID projectId,
      @PathVariable UUID docId) {
    ProjectDocService.Download file = service.download(projectId, docId, userId(account));
    String name = file.fileName() == null ? "document" : file.fileName();
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString())
        .body(new FileSystemResource(file.path()));
  }

  @DeleteMapping("/{docId}")
  public ResponseEntity<Void> delete(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID projectId,
      @PathVariable UUID docId) {
    service.delete(projectId, docId, userId(account));
    return ResponseEntity.noContent().build();
  }

  private UUID userId(AuthenticatedAccount account) {
    if (account == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    return account.getUserId();
  }
}
