package com.example.rafiq.project.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.auth.config.SecurityConfig;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.project.dto.ProjectDetail;
import com.example.rafiq.project.dto.UpdateProjectRequest;
import com.example.rafiq.project.entity.Project;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectStatus;
import com.example.rafiq.project.service.ProjectService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProjectController.class)
@Import(SecurityConfig.class)
class ProjectControllerTest {

  private static final String PROJECTS = "/api/v1/projects";
  private static final UUID CREATOR_ID = UUID.randomUUID();
  private static final AuthenticatedAccount CREATOR =
      new AuthenticatedAccount(CREATOR_ID, "student", Set.of("STUDENT"));

  @Autowired private MockMvc mockMvc;
  @MockitoBean private ProjectService service;

  @Test
  void createsProjectForTheAuthenticatedAccount() throws Exception {
    UUID courseId = UUID.randomUUID();
    Instant dueDate = Instant.now().plus(7, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
    Project project = new Project("Group project", "Design report", courseId, dueDate, CREATOR_ID);
    project.setId(UUID.randomUUID());
    when(service.createProject(CREATOR_ID, "Group project", "Design report", courseId, dueDate))
        .thenReturn(project);

    mockMvc
        .perform(
            post(PROJECTS)
                .with(authentication(creatorAuthentication()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"title":" Group project ","description":"Design report",
                     "courseId":"%s","dueDate":"%s"}
                    """
                        .formatted(courseId, dueDate)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(project.getId().toString()))
        .andExpect(jsonPath("$.title").value("Group project"))
        .andExpect(jsonPath("$.courseId").value(courseId.toString()))
        .andExpect(jsonPath("$.status").value("ACTIVE"))
        .andExpect(jsonPath("$.totalTasks").value(0))
        .andExpect(jsonPath("$.collaborators[0].userId").value(CREATOR_ID.toString()))
        .andExpect(jsonPath("$.collaborators[0].role").value("OWNER"));
  }

  @Test
  void rejectsInvalidTitlesBeforeCallingTheService() throws Exception {
    for (String body :
        List.of("{}", "{\"title\":\"   \"}", "{\"title\":\"" + "a".repeat(256) + "\"}")) {
      mockMvc
          .perform(
              post(PROJECTS)
                  .with(authentication(creatorAuthentication()))
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(body))
          .andExpect(status().isBadRequest());
    }
    verifyNoInteractions(service);
  }

  @Test
  void rejectsPastDeadlinesBeforeCallingTheService() throws Exception {
    Instant yesterday = Instant.now().minus(1, ChronoUnit.DAYS);
    mockMvc
        .perform(
            post(PROJECTS)
                .with(authentication(creatorAuthentication()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"title":"Personal project","dueDate":"%s"}
                    """
                        .formatted(yesterday)))
        .andExpect(status().isBadRequest())
        .andExpect(
            jsonPath("$.fieldErrors.dueDate").value("Deadline must be in the present or future"));
    verifyNoInteractions(service);
  }

  @Test
  void patchDistinguishesExplicitNullFromOmittedFields() throws Exception {
    UUID projectId = UUID.randomUUID();
    when(service.updateProject(eq(projectId), eq(CREATOR_ID), any()))
        .thenAnswer(
            invocation -> {
              UpdateProjectRequest request = invocation.getArgument(2);
              assertThat(request.hasDueDate()).isTrue();
              assertThat(request.dueDate()).isNull();
              assertThat(request.hasDescription()).isFalse();
              return new ProjectDetail(
                  projectId,
                  "Project",
                  "Description",
                  null,
                  null,
                  ProjectStatus.ACTIVE,
                  null,
                  ProjectMemberRole.OWNER,
                  List.of());
            });

    mockMvc
        .perform(
            patch(PROJECTS + "/" + projectId)
                .with(authentication(creatorAuthentication()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"dueDate\":null}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(projectId.toString()));
  }

  @Test
  void requiresAnAuthenticatedAccount() throws Exception {
    mockMvc
        .perform(
            post(PROJECTS)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Personal project\"}"))
        .andExpect(status().isUnauthorized());
    verifyNoInteractions(service);
  }

  private static Authentication creatorAuthentication() {
    return new UsernamePasswordAuthenticationToken(
        CREATOR, null, List.of(new SimpleGrantedAuthority("ROLE_STUDENT")));
  }
}
