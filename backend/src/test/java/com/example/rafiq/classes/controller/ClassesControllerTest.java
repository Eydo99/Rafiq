package com.example.rafiq.classes.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.auth.config.SecurityConfig;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.classes.api.ClassWorkspaceDtos.*;
import com.example.rafiq.classes.service.ClassWorkspaceService;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

@WebMvcTest(ClassesController.class)
@Import({SecurityConfig.class, ClassesControllerTest.StubConfig.class})
class ClassesControllerTest {

  private static final UUID STUDENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000101");
  private static final UUID COURSE_ID = UUID.fromString("00000000-0000-0000-0000-000000000202");
  private static final AuthenticatedAccount STUDENT =
      new AuthenticatedAccount(STUDENT_ID, "student_1", Set.of("STUDENT"));

  @Autowired private MockMvc mockMvc;
  @Autowired private ClassWorkspaceService service;

  @BeforeEach
  void resetMocks() {
    reset(service);
  }

  @Test
  void rejectsUnauthenticatedRequestsWithUnauthorized() throws Exception {
    mockMvc.perform(get("/api/v1/classes")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/v1/classes/" + COURSE_ID)).andExpect(status().isUnauthorized());
    verifyNoInteractions(service);
  }

  @Test
  void listsEnrolledClassesWithPrivateNoStoreCaching() throws Exception {
    ClassCard card = sampleCard(true);
    when(service.listClasses(STUDENT_ID)).thenReturn(new Items<>(List.of(card)));

    mockMvc
        .perform(get("/api/v1/classes").with(authentication(studentAuth())))
        .andExpect(status().isOk())
        .andExpect(header().string("Cache-Control", Matchers.containsString("no-store")))
        .andExpect(header().string("Cache-Control", Matchers.containsString("private")))
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(jsonPath("$.items[0].id").value(COURSE_ID.toString()))
        .andExpect(jsonPath("$.items[0].name").value("Algorithms"))
        .andExpect(jsonPath("$.items[0].code").value("CSE301"))
        .andExpect(jsonPath("$.items[0].isPinned").value(true));

    verify(service).listClasses(STUDENT_ID);
  }

  @Test
  void returnsClassDetailForEnrolledCourse() throws Exception {
    ClassDetail detail =
        new ClassDetail(
            sampleCard(false),
            OffsetDateTime.parse("2026-09-01T08:00:00Z"),
            List.of(new ClassAdmin(UUID.randomUUID(), "leader_1", "Class Leader")),
            List.of(
                new ClassAnnouncement(
                    UUID.randomUUID(),
                    "Midterm Notice",
                    "Bring calculators.",
                    true,
                    "leader_1",
                    OffsetDateTime.parse("2026-10-01T10:00:00Z"))),
            List.of(),
            List.of());
    when(service.getClassDetail(STUDENT_ID, COURSE_ID)).thenReturn(detail);

    mockMvc
        .perform(get("/api/v1/classes/" + COURSE_ID).with(authentication(studentAuth())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.course.code").value("CSE301"))
        .andExpect(jsonPath("$.admins[0].username").value("leader_1"))
        .andExpect(jsonPath("$.announcements[0].isImportant").value(true));
  }

  @Test
  void returnsNotFoundForUnenrolledCourse() throws Exception {
    when(service.getClassDetail(STUDENT_ID, COURSE_ID))
        .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));

    mockMvc
        .perform(get("/api/v1/classes/" + COURSE_ID).with(authentication(studentAuth())))
        .andExpect(status().isNotFound());
  }

  @Test
  void pinEndpointRequiresCsrfAndUpdatesPinState() throws Exception {
    mockMvc
        .perform(
            patch("/api/v1/classes/" + COURSE_ID + "/pin")
                .with(authentication(studentAuth()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pinned\":true}"))
        .andExpect(status().isForbidden());

    when(service.setPinned(STUDENT_ID, COURSE_ID, true))
        .thenReturn(new PinClassResponse(COURSE_ID, true));

    mockMvc
        .perform(
            patch("/api/v1/classes/" + COURSE_ID + "/pin")
                .with(authentication(studentAuth()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pinned\":true}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.courseId").value(COURSE_ID.toString()))
        .andExpect(jsonPath("$.isPinned").value(true));
  }

  private static Authentication studentAuth() {
    return new UsernamePasswordAuthenticationToken(
        STUDENT, null, List.of(new SimpleGrantedAuthority("ROLE_STUDENT")));
  }

  private static ClassCard sampleCard(boolean pinned) {
    return new ClassCard(
        COURSE_ID,
        "Algorithms",
        "CSE301",
        (short) 3,
        (short) 2023,
        "Fall",
        "2026/2027",
        "active",
        "Design and analysis of algorithms.",
        "Dr. Nadia Hassan",
        List.of("Eng. Omar", "Eng. Salma"),
        (short) 2,
        pinned,
        5,
        null,
        null);
  }

  @TestConfiguration
  static class StubConfig {
    @Bean
    ClassWorkspaceService classWorkspaceService() {
      return mock(ClassWorkspaceService.class);
    }
  }
}
