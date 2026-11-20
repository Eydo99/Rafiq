package com.example.rafiq.resources.controller;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WorkspaceResourcesIntegrationTest {
  private static final String BASE = "/api/v1/resources";
  @Autowired private MockMvc mvc;
  @Autowired private JdbcClient jdbc;
  @Autowired private PasswordEncoder passwords;

  @Test
  void browserSessionSeesOnlyItsCoursesAndTracking() throws Exception {
    UUID student = student("resource-test");
    UUID other = student("resource-other");
    UUID course = course("Algorithms");
    UUID privateCourse = course("Private course");
    enroll(student, course);
    enroll(other, privateCourse);
    UUID sheet = resource(course, "sheet", "Graph assignment");
    resource(course, "lab", "Graph lab");
    UUID lecture = resource(course, "lecture", "Graph lecture");
    resource(course, "reference", "Graph reference");
    resource(privateCourse, "sheet", "Graph hidden");
    jdbc.sql("insert into resource_assignment values (?, now() + interval '1 day')")
        .param(sheet).update();
    jdbc.sql("insert into user_resource_progress (user_id, resource_id, submitted_at) values (?, ?, now())")
        .param(student).param(sheet).update();
    jdbc.sql("insert into user_resource_progress (user_id, resource_id, current_page) values (?, ?, 4)")
        .param(student).param(lecture).update();
    jdbc.sql("insert into resource_bookmark (user_id, resource_id) values (?, ?)")
        .param(student).param(lecture).update();

    mvc.perform(get(BASE + "/overview")).andExpect(status().isUnauthorized());
    MockHttpSession session = login();
    mvc.perform(get("/api/auth/session").session(session))
        .andExpect(status().isOk()).andExpect(jsonPath("$.userId").value(student.toString()));
    mvc.perform(get(BASE + "/enrolled-courses").session(session))
        .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1));
    mvc.perform(get(BASE + "/search").session(session).param("q", "gRaPh"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(4));
    mvc.perform(get(BASE + "/search").session(session).param("courseId", privateCourse.toString()))
        .andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
    mvc.perform(get(BASE + "/sheets-labs").session(session).param("q", "graph")
        .param("submissionStatus", "submitted"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(jsonPath("$.items[0].submissionUrl").value("https://example.test/submission"));
    mvc.perform(get(BASE + "/sheets-labs").session(session).param("submissionStatus", "unsubmitted"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].title").value("Graph lab"));
    mvc.perform(get(BASE + "/overview").session(session))
        .andExpect(status().isOk()).andExpect(jsonPath("$.continuing[0].position.current").value(4))
        .andExpect(jsonPath("$.dueSoon").isEmpty()).andExpect(jsonPath("$.classActivity.length()").value(4));
    mvc.perform(get(BASE + "/lectures").session(session))
        .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].title").value("Graph lecture"));
    mvc.perform(get(BASE + "/materials").session(session))
        .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].title").value("Graph reference"));
    mvc.perform(get(BASE + "/saved").session(session))
        .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(lecture.toString()));

    String token = csrf(session);
    String folderResponse = mvc.perform(post(BASE + "/saved/folders").session(session)
        .header("X-CSRF-TOKEN", token).contentType("application/json").content("{\"name\":\"Revision\"}"))
        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    String folderId = JsonPath.read(folderResponse, "$.id");
    mvc.perform(patch(BASE + "/saved/{id}", lecture).session(session).header("X-CSRF-TOKEN", token)
        .contentType("application/json").content("{\"folderId\":\"" + folderId + "\"}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.folderId").value(folderId));
    mvc.perform(patch(BASE + "/saved/{id}", lecture).session(session).header("X-CSRF-TOKEN", token)
        .contentType("application/json").content("{\"folderId\":null}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.folderId").doesNotExist());
  }

  private MockHttpSession login() throws Exception {
    var tokenResult = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
    MockHttpSession session = (MockHttpSession) tokenResult.getRequest().getSession(false);
    assertNotNull(session);
    String token = JsonPath.read(tokenResult.getResponse().getContentAsString(), "$.token");
    return (MockHttpSession) mvc.perform(post("/api/auth/login").session(session)
        .header("X-CSRF-TOKEN", token).contentType("application/json")
        .content("{\"email\":\"resource-test@example.test\",\"password\":\"test-password-only\"}"))
        .andExpect(status().isNoContent()).andReturn().getRequest().getSession(false);
  }

  private String csrf(MockHttpSession session) throws Exception {
    return JsonPath.read(mvc.perform(get("/api/auth/csrf").session(session))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.token");
  }

  private UUID student(String username) {
    UUID id = UUID.randomUUID();
    String email = username + "@example.test";
    jdbc.sql("insert into app_user (id, username, original_email, canonical_email) values (?, ?, ?, ?)")
        .param(id).param(username).param(email).param(email).update();
    jdbc.sql("insert into password_credential (user_id, password_hash) values (?, ?)")
        .param(id).param(passwords.encode("test-password-only")).update();
    jdbc.sql("insert into app_user_role (user_id, role_code) values (?, 'STUDENT')").param(id).update();
    return id;
  }

  private UUID course(String name) {
    UUID id = UUID.randomUUID();
    jdbc.sql("insert into course (id, name) values (?, ?)").param(id).param(name).update();
    return id;
  }

  private void enroll(UUID user, UUID course) {
    jdbc.sql("insert into student_course (user_id, course_id) values (?, ?)").param(user).param(course).update();
  }

  private UUID resource(UUID course, String kind, String title) {
    UUID id = UUID.randomUUID();
    jdbc.sql("insert into resource (id, course_id, kind, title, resource_url, submission_url) values (?, ?, ?, ?, ?, ?)")
        .param(id).param(course).param(kind).param(title).param("https://example.test/resource")
        .param("https://example.test/submission").update();
    return id;
  }
}
