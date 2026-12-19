package com.example.rafiq.resources.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class WorkspaceResourceDtos {
  private WorkspaceResourceDtos() {}

  public record Items<T>(List<T> items) {}

  public record Course(UUID id, String name) {}

  public record Summary(
      UUID id, String kind, String title, String courseName, String resourceUrl) {}

  public record Search(List<Summary> items, boolean hasMore) {}

  public record Assignment(
      UUID id,
      String kind,
      String title,
      String courseName,
      OffsetDateTime dueAt,
      String resourceUrl,
      String submissionUrl,
      String submissionStatus,
      OffsetDateTime submittedAt) {}

  public record PagePosition(String kind, int current, Integer total) {}

  public record Resume(Summary resource, PagePosition position, Integer progressPercent) {}

  public record Deadline(Summary resource, OffsetDateTime dueAt, boolean overdue) {}

  public record NextDue(UUID resourceId, String title, OffsetDateTime dueAt) {}

  public record CourseOverview(
      UUID id,
      String code,
      String name,
      int lecturesOpened,
      int lecturesTotal,
      int sheetsLabsToDo,
      NextDue nextDue) {}

  public record Activity(String id, Summary resource, String change, OffsetDateTime occurredAt) {}

  public record ClassmateHelpItem(
      UUID id,
      UUID resourceId,
      String resourceKind,
      String resourceTitle,
      UUID courseId,
      String courseName,
      String authorName,
      boolean authoredByViewer,
      String title,
      String category,
      String body,
      String resourceUrl,
      String status,
      int helpfulCount,
      boolean viewerHelped,
      OffsetDateTime dueAt,
      OffsetDateTime createdAt) {}

  public record Overview(
      String displayName,
      String scope,
      UUID courseId,
      boolean canModerateHelp,
      OffsetDateTime lastClassUpdateAt,
      List<Resume> continuing,
      List<Deadline> dueSoon,
      List<CourseOverview> courses,
      List<Activity> classUpdates,
      List<Activity> classActivity,
      List<ClassmateHelpItem> classmateHelp,
      List<ClassmateHelpItem> pendingClassmateHelp) {}

  public record UpdateProgressRequest(
      Integer currentPage,
      Integer totalPages,
      Integer currentProblem,
      Integer totalProblems,
      Boolean finished) {}

  public record SubmitClassmateHelpRequest(
      UUID resourceId,
      String title,
      String category,
      String body,
      String resourceUrl,
      Boolean noGradedSolutionsConfirmed) {}

  public record ModerateClassmateHelpRequest(String status, String reason) {}

  public record HelpVoteResponse(UUID helpId, int helpfulCount, boolean viewerHelped) {}

  public record Folder(UUID id, String name) {}

  public record Bookmark(
      UUID id, Summary resource, UUID courseId, UUID folderId, String openUrl) {}

  public record SavedLibrary(List<Folder> folders, List<Bookmark> items) {}

  public record CreateFolder(String name) {}

  public record MoveBookmark(UUID folderId) {}
}
