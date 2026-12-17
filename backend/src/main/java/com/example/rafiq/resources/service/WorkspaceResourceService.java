package com.example.rafiq.resources.service;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.resources.api.WorkspaceResourceDtos.*;
import com.example.rafiq.resources.persistence.ClassmateHelpStore;
import com.example.rafiq.resources.persistence.ClassmateHelpStore.HelpTarget;
import com.example.rafiq.resources.persistence.ClassmateHelpStore.ModerationTarget;
import com.example.rafiq.resources.persistence.ClassmateHelpStore.VoteTarget;
import com.example.rafiq.resources.persistence.SavedResourceStore;
import com.example.rafiq.resources.persistence.WorkspaceResourceQueries;
import com.example.rafiq.resources.persistence.WorkspaceResourceQueries.EnrolledResourceTarget;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class WorkspaceResourceService {
  private static final Set<String> HELP_CATEGORIES =
      Set.of("explanation", "similar-example", "common-mistakes");
  private static final Set<String> MODERATION_DECISIONS = Set.of("approved", "rejected");

  private final WorkspaceResourceQueries resources;
  private final SavedResourceStore saved;
  private final ClassmateHelpStore helpStore;

  public WorkspaceResourceService(
      WorkspaceResourceQueries resources,
      SavedResourceStore saved,
      ClassmateHelpStore helpStore) {
    this.resources = resources;
    this.saved = saved;
    this.helpStore = helpStore;
  }

  @Transactional(readOnly = true)
  public Overview overview(AuthenticatedAccount student, UUID courseId, String scope) {
    UUID id = student.getUserId();
    Set<String> roles = student.getRoleCodes();
    boolean canModerate = helpStore.canModerateAnyCourse(id, roles, courseId);
    List<Activity> updates = resources.activity(id, courseId, scope);
    List<ClassmateHelpItem> pending =
        canModerate ? helpStore.listPendingForModerator(id, roles, courseId) : List.of();

    return new Overview(
        student.getUsername(),
        scope,
        courseId,
        canModerate,
        resources.lastClassUpdateAt(id, courseId),
        resources.continuing(id, courseId, scope),
        resources.dueSoon(id, courseId, scope),
        resources.courseOverviews(id, courseId, scope),
        updates,
        updates,
        helpStore.listForOverview(id, courseId, scope),
        pending);
  }

  @Transactional
  public Resume updateProgress(UUID studentId, UUID resourceId, UpdateProgressRequest request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Progress payload is required");
    }
    validatePositiveOrNull(request.currentPage(), "currentPage");
    validatePositiveOrNull(request.totalPages(), "totalPages");
    validatePositiveOrNull(request.currentProblem(), "currentProblem");
    validatePositiveOrNull(request.totalProblems(), "totalProblems");
    if (request.currentPage() == null
        && request.totalPages() == null
        && request.currentProblem() == null
        && request.totalProblems() == null
        && request.finished() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Provide at least one progress field");
    }

    EnrolledResourceTarget target =
        resources
            .findEnrolledTrackableResource(studentId, resourceId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Resource not found in your courses"));

    if ("lecture".equals(target.kind())
        && (request.currentProblem() != null || request.totalProblems() != null)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Problem tracking applies only to sheets and labs");
    }

    return resources
        .upsertProgress(
            studentId,
            resourceId,
            request.currentPage(),
            request.totalPages(),
            request.currentProblem(),
            request.totalProblems(),
            request.finished())
        .orElse(null);
  }

  @Transactional
  public ClassmateHelpItem submitClassmateHelp(
      AuthenticatedAccount student, SubmitClassmateHelpRequest request) {
    if (request == null || !Boolean.TRUE.equals(request.noGradedSolutionsConfirmed())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Confirm that this material does not include solutions to graded work");
    }
    if (request.resourceId() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a sheet or lab");
    }
    String category = request.category() == null ? "" : request.category().strip();
    if (!HELP_CATEGORIES.contains(category)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid help category");
    }
    String title = normalizeRequiredText(request.title(), 160, "Enter a title up to 160 characters");
    String body =
        normalizeRequiredText(request.body(), 4000, "Enter an explanation up to 4000 characters");
    String resourceUrl = normalizeOptionalHttpUrl(request.resourceUrl());

    HelpTarget target =
        helpStore
            .findResourceTarget(request.resourceId(), student.getUserId())
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resource not found"));

    if (!target.enrolled()) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You must be enrolled in this course to contribute");
    }
    if (!target.released()
        || (!"sheet".equals(target.kind()) && !"lab".equals(target.kind()))) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Classmate help must be linked to a released sheet or lab");
    }

    return helpStore.create(
        student.getUserId(), request.resourceId(), title, category, body, resourceUrl);
  }

  @Transactional
  public ClassmateHelpItem moderateClassmateHelp(
      AuthenticatedAccount actor, UUID helpId, ModerateClassmateHelpRequest request) {
    if (request == null || request.status() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Moderation status is required");
    }
    String decision = request.status().strip();
    if (!MODERATION_DECISIONS.contains(decision)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Moderation status must be approved or rejected");
    }
    String reason = normalizeOptionalReason(request.reason());

    ModerationTarget target =
        helpStore
            .findModerationTarget(helpId, actor.getUserId())
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Classmate help item not found"));

    if (!isAuthorizedToModerate(actor.getRoleCodes(), target)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN,
          "Only the class leader, a course moderator, or an admin can moderate classmate help");
    }

    return helpStore
        .updateModeration(helpId, actor.getUserId(), decision, reason)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Classmate help item not found"));
  }

  @Transactional
  public HelpVoteResponse voteClassmateHelp(UUID studentId, UUID helpId) {
    requireApprovedEnrolledVoteTarget(studentId, helpId);
    return helpStore.addVote(helpId, studentId);
  }

  @Transactional
  public HelpVoteResponse unvoteClassmateHelp(UUID studentId, UUID helpId) {
    requireApprovedEnrolledVoteTarget(studentId, helpId);
    return helpStore.removeVote(helpId, studentId);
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

  private void requireApprovedEnrolledVoteTarget(UUID studentId, UUID helpId) {
    VoteTarget target =
        helpStore
            .findVoteTarget(helpId, studentId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Classmate help item not found"));
    if (!target.enrolled()) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You must be enrolled in this course to vote");
    }
    if (!"approved".equals(target.status())) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "Only approved classmate help items can receive votes");
    }
  }

  private static boolean isAuthorizedToModerate(
      Set<String> globalRoles, ModerationTarget target) {
    if (globalRoles.contains("ADMIN")) {
      return true;
    }
    if (!target.enrolled()) {
      return false;
    }
    if ("CLASS_LEADER".equals(target.memberRole()) || "MODERATOR".equals(target.memberRole())) {
      return true;
    }
    return globalRoles.contains("CLASS_LEADER") || globalRoles.contains("MODERATOR");
  }

  private static void validatePositiveOrNull(Integer value, String field) {
    if (value != null && value < 1) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " must be at least 1");
    }
  }

  private static String normalizeRequiredText(String raw, int maxCodePoints, String message) {
    String text = raw == null ? "" : raw.strip();
    if (text.isEmpty() || text.codePointCount(0, text.length()) > maxCodePoints) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    return text;
  }

  private static String normalizeOptionalReason(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    String text = raw.strip();
    if (text.codePointCount(0, text.length()) > 300) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Reason must be up to 300 characters");
    }
    return text;
  }

  private static String normalizeOptionalHttpUrl(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    String trimmed = raw.strip();
    if (trimmed.length() > 2000) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link is too long");
    }
    try {
      URI uri = URI.create(trimmed);
      String scheme = uri.getScheme();
      if ((!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))
          || uri.getHost() == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Resource link must be a valid http or https URL");
      }
      return trimmed;
    } catch (IllegalArgumentException ex) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Resource link must be a valid http or https URL");
    }
  }

  private ResponseStatusException bookmarkNotFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Bookmark or folder not found");
  }
}
