package com.example.rafiq.resources.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class WorkspaceResourceDtos {
  private WorkspaceResourceDtos() {}

  public record Items<T>(List<T> items) {}
  public record Course(UUID id, String name) {}
  public record Summary(UUID id, String kind, String title, String courseName, String resourceUrl) {}
  public record Search(List<Summary> items, boolean hasMore) {}
  public record Assignment(
      UUID id, String kind, String title, String courseName, OffsetDateTime dueAt,
      String resourceUrl, String submissionUrl, String submissionStatus, OffsetDateTime submittedAt) {}
  public record PagePosition(String kind, int current, Integer total) {}
  public record Resume(Summary resource, PagePosition position, Integer progressPercent) {}
  public record Deadline(Summary resource, OffsetDateTime dueAt) {}
  public record Activity(String id, Summary resource, String change, OffsetDateTime occurredAt) {}
  public record Overview(String displayName, List<Resume> continuing, List<Deadline> dueSoon,
                         List<Activity> classActivity) {}
  public record Folder(UUID id, String name) {}
  public record Bookmark(UUID id, Summary resource, UUID courseId, UUID folderId, String openUrl) {}
  public record SavedLibrary(List<Folder> folders, List<Bookmark> items) {}
  public record CreateFolder(String name) {}
  public record MoveBookmark(UUID folderId) {}
}
