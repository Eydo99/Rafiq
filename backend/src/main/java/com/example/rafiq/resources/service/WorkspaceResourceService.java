package com.example.rafiq.resources.service;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.resources.api.WorkspaceResourceDtos.*;
import com.example.rafiq.resources.persistence.SavedResourceStore;
import com.example.rafiq.resources.persistence.WorkspaceResourceQueries;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class WorkspaceResourceService {
  private final WorkspaceResourceQueries resources;
  private final SavedResourceStore saved;

  public WorkspaceResourceService(WorkspaceResourceQueries resources, SavedResourceStore saved) {
    this.resources = resources;
    this.saved = saved;
  }

  @Transactional(readOnly = true)
  public Overview overview(AuthenticatedAccount student) {
    UUID id = student.getUserId();
    return new Overview(
        student.getUsername(),
        resources.continuing(id),
        resources.dueSoon(id),
        resources.activity(id));
  }

  public Items<Course> courses(UUID student) {
    return new Items<>(resources.courses(student));
  }

  public Search search(UUID student, String query, String kind, UUID courseId) {
    List<Summary> rows = resources.list(student, query, kind, courseId, true);
    return new Search(rows.stream().limit(20).toList(), rows.size() > 20);
  }

  public Items<Summary> lectures(UUID student, String query, UUID courseId) {
    return new Items<>(resources.list(student, query, "lecture", courseId, false));
  }

  public Items<Assignment> assignments(
      UUID student, String query, String kind, UUID courseId, String status) {
    return new Items<>(resources.assignments(student, query, kind, courseId, status));
  }

  @Transactional(readOnly = true)
  public SavedLibrary saved(UUID student) {
    return new SavedLibrary(saved.folders(student), saved.bookmarks(student, null));
  }

  @Transactional
  public Folder createFolder(UUID student, String label) {
    String name = label == null ? "" : label.strip();
    if (name.isEmpty() || name.codePointCount(0, name.length()) > 80) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Enter a folder name up to 80 characters");
    }
    return saved
        .createFolder(student, name)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.CONFLICT, "A folder with that name already exists"));
  }

  @Transactional
  public Bookmark moveBookmark(UUID student, UUID bookmark, UUID folder) {
    if (!saved.move(student, bookmark, folder)) throw bookmarkNotFound();
    return saved.bookmarks(student, bookmark).stream()
        .findFirst()
        .orElseThrow(this::bookmarkNotFound);
  }

  private ResponseStatusException bookmarkNotFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Bookmark or folder not found");
  }
}
