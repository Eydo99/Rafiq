package com.example.rafiq.resources.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.resources.api.WorkspaceResourceDtos.ClassmateHelpItem;
import com.example.rafiq.resources.api.WorkspaceResourceDtos.ModerateClassmateHelpRequest;
import com.example.rafiq.resources.api.WorkspaceResourceDtos.SubmitClassmateHelpRequest;
import com.example.rafiq.resources.api.WorkspaceResourceDtos.UpdateProgressRequest;
import com.example.rafiq.resources.persistence.ClassmateHelpStore;
import com.example.rafiq.resources.persistence.ClassmateHelpStore.HelpTarget;
import com.example.rafiq.resources.persistence.ClassmateHelpStore.ModerationTarget;
import com.example.rafiq.resources.persistence.SavedResourceStore;
import com.example.rafiq.resources.persistence.WorkspaceResourceQueries;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ResourcesOverviewServiceTest {
  private static final UUID STUDENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000010");
  private static final UUID COURSE_ID = UUID.fromString("10000000-0000-0000-0000-000000000010");
  private static final UUID SHEET_ID = UUID.fromString("20000000-0000-0000-0000-000000000010");
  private static final UUID HELP_ID = UUID.fromString("30000000-0000-0000-0000-000000000010");

  private WorkspaceResourceQueries queries;
  private SavedResourceStore saved;
  private ClassmateHelpStore helpStore;
  private WorkspaceResourceService service;

  @BeforeEach
  void setUp() {
    queries = mock(WorkspaceResourceQueries.class);
    saved = mock(SavedResourceStore.class);
    helpStore = mock(ClassmateHelpStore.class);
    service = new WorkspaceResourceService(queries, saved, helpStore);
  }

  @Test
  void adminCanApproveAnyCourseClassmateHelpWithoutCourseEnrollment() {
    AuthenticatedAccount admin =
        new AuthenticatedAccount(STUDENT_ID, "rafiq-admin", Set.of("ADMIN"));
    when(helpStore.findModerationTarget(HELP_ID, STUDENT_ID))
        .thenReturn(Optional.of(new ModerationTarget(HELP_ID, COURSE_ID, false, null)));
    ClassmateHelpItem approved = sampleHelpItem("approved");
    when(helpStore.updateModeration(HELP_ID, STUDENT_ID, "approved", null))
        .thenReturn(Optional.of(approved));

    ClassmateHelpItem result =
        service.moderateClassmateHelp(
            admin, HELP_ID, new ModerateClassmateHelpRequest("approved", null));

    assertEquals("approved", result.status());
    verify(helpStore).updateModeration(HELP_ID, STUDENT_ID, "approved", null);
  }

  @Test
  void enrolledClassLeaderCanApproveUsingClassRole() {
    AuthenticatedAccount leader =
        new AuthenticatedAccount(STUDENT_ID, "class-leader", Set.of("STUDENT"));
    when(helpStore.findModerationTarget(HELP_ID, STUDENT_ID))
        .thenReturn(Optional.of(new ModerationTarget(HELP_ID, COURSE_ID, true, "LEADER")));
    when(helpStore.updateModeration(HELP_ID, STUDENT_ID, "approved", null))
        .thenReturn(Optional.of(sampleHelpItem("approved")));

    ClassmateHelpItem result =
        service.moderateClassmateHelp(
            leader, HELP_ID, new ModerateClassmateHelpRequest("approved", null));

    assertEquals("approved", result.status());
  }

  @Test
  void rejectsModerationFromStudentWithoutLeaderModeratorOrAdminRole() {
    AuthenticatedAccount student =
        new AuthenticatedAccount(STUDENT_ID, "student1", Set.of("STUDENT"));
    when(helpStore.findModerationTarget(HELP_ID, STUDENT_ID))
        .thenReturn(Optional.of(new ModerationTarget(HELP_ID, COURSE_ID, true, "STUDENT")));

    ResponseStatusException ex =
        assertThrows(
            ResponseStatusException.class,
            () ->
                service.moderateClassmateHelp(
                    student, HELP_ID, new ModerateClassmateHelpRequest("approved", null)));

    assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
  }

  @Test
  void rejectsSubmissionWithoutNoGradedSolutionsConfirmation() {
    AuthenticatedAccount student =
        new AuthenticatedAccount(STUDENT_ID, "student1", Set.of("STUDENT"));

    ResponseStatusException ex =
        assertThrows(
            ResponseStatusException.class,
            () ->
                service.submitClassmateHelp(
                    student,
                    new SubmitClassmateHelpRequest(
                        SHEET_ID, "Hint", "explanation", "Walkthrough", null, false)));

    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
  }

  @Test
  void rejectsSubmissionForUnenrolledCourse() {
    AuthenticatedAccount student =
        new AuthenticatedAccount(STUDENT_ID, "student1", Set.of("STUDENT"));
    when(helpStore.findResourceTarget(SHEET_ID, STUDENT_ID))
        .thenReturn(Optional.of(new HelpTarget(SHEET_ID, COURSE_ID, "sheet", true, false)));

    ResponseStatusException ex =
        assertThrows(
            ResponseStatusException.class,
            () ->
                service.submitClassmateHelp(
                    student,
                    new SubmitClassmateHelpRequest(
                        SHEET_ID, "Hint", "explanation", "Walkthrough", null, true)));

    assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
  }

  @Test
  void rejectsInvalidProgressNumbers() {
    ResponseStatusException ex =
        assertThrows(
            ResponseStatusException.class,
            () ->
                service.updateProgress(
                    STUDENT_ID, SHEET_ID, new UpdateProgressRequest(0, 10, null, null, false)));

    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    assertTrue(ex.getReason() != null && !ex.getReason().isBlank());
  }

  private static ClassmateHelpItem sampleHelpItem(String status) {
    return new ClassmateHelpItem(
        HELP_ID,
        SHEET_ID,
        "sheet",
        "Sheet 4",
        COURSE_ID,
        "Computer Networks",
        "Mariam Adel",
        false,
        "Subnet masks, step by step",
        "explanation",
        "Walkthrough",
        null,
        status,
        0,
        false,
        OffsetDateTime.now().plusDays(2),
        OffsetDateTime.now());
  }
}
