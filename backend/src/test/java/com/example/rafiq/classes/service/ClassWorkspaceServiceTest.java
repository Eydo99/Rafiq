package com.example.rafiq.classes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.rafiq.classes.api.ClassWorkspaceDtos.*;
import com.example.rafiq.classes.persistence.ClassWorkspaceQueries;
import com.example.rafiq.classes.persistence.ClassWorkspaceQueries.CourseRecord;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ClassWorkspaceServiceTest {

  private static final UUID STUDENT = UUID.randomUUID();
  private static final UUID COURSE = UUID.randomUUID();

  private ClassWorkspaceQueries queries;
  private ClassWorkspaceService service;

  @BeforeEach
  void setUp() {
    queries = mock(ClassWorkspaceQueries.class);
    service = new ClassWorkspaceService(queries);
  }

  @Test
  void parsesTeachingAssistantsFromJsonArrayOrDelimitedText() {
    assertEquals(List.of(), ClassWorkspaceQueries.parseTeachingAssistants(null));
    assertEquals(List.of(), ClassWorkspaceQueries.parseTeachingAssistants("   "));
    assertEquals(
        List.of("Eng. Omar", "Eng. Salma"),
        ClassWorkspaceQueries.parseTeachingAssistants("Eng. Omar, Eng. Salma"));
    assertEquals(
        List.of("Eng. Omar", "Eng. Salma"),
        ClassWorkspaceQueries.parseTeachingAssistants("[\"Eng. Omar\", \"Eng. Salma\"]"));
  }

  @Test
  void rejectsMissingCourseEnrollmentWithNotFound() {
    when(queries.enrolledCourse(STUDENT, COURSE)).thenReturn(Optional.empty());

    ResponseStatusException ex =
        assertThrows(ResponseStatusException.class, () -> service.getClassDetail(STUDENT, COURSE));

    assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
  }

  @Test
  void aggregatesCourseDetailFromQueries() {
    ClassCard card =
        new ClassCard(
            COURSE,
            "Operating Systems",
            "CSE312",
            (short) 3,
            (short) 2023,
            "Spring",
            "2026/2027",
            "upcoming",
            "Processes, memory, and filesystems.",
            "Dr. Karim",
            List.of("Eng. Huda"),
            null,
            false,
            2,
            null,
            null);
    OffsetDateTime created = OffsetDateTime.parse("2026-09-01T00:00:00Z");
    when(queries.enrolledCourse(STUDENT, COURSE)).thenReturn(Optional.of(new CourseRecord(card, created)));
    when(queries.admins(COURSE)).thenReturn(List.of());
    when(queries.announcements(COURSE)).thenReturn(List.of());
    when(queries.recentActivity(COURSE)).thenReturn(List.of());
    when(queries.upcomingEvents(STUDENT, COURSE)).thenReturn(List.of());

    ClassDetail detail = service.getClassDetail(STUDENT, COURSE);

    assertEquals(card, detail.course());
    assertEquals(created, detail.createdAt());
    verify(queries).admins(COURSE);
    verify(queries).announcements(COURSE);
    verify(queries).recentActivity(COURSE);
    verify(queries).upcomingEvents(STUDENT, COURSE);
  }

  @Test
  void validatesAndUpdatesPinState() {
    ResponseStatusException bad =
        assertThrows(ResponseStatusException.class, () -> service.setPinned(STUDENT, COURSE, null));
    assertEquals(HttpStatus.BAD_REQUEST, bad.getStatusCode());

    when(queries.setPinned(STUDENT, COURSE, true)).thenReturn(false);
    ResponseStatusException notFound =
        assertThrows(ResponseStatusException.class, () -> service.setPinned(STUDENT, COURSE, true));
    assertEquals(HttpStatus.NOT_FOUND, notFound.getStatusCode());

    when(queries.setPinned(STUDENT, COURSE, true)).thenReturn(true);
    PinClassResponse ok = service.setPinned(STUDENT, COURSE, true);
    assertTrue(ok.isPinned());
    assertEquals(COURSE, ok.courseId());
  }
}
