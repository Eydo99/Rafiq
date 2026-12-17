package com.example.rafiq.classes.controller;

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
class ClassesIntegrationTest {
  private static final String BASE = "/api/v1/classes";

  @Autowired private MockMvc mvc;
  @Autowired private JdbcClient jdbc;
  @Autowired private PasswordEncoder passwords;

  @Test
  void studentSeesOnlyEnrolledCoursesAndCanPinAndOpenWorkspace() throws Exception {
    UUID student = user("classes-student");
    UUID admin = user("classes-admin");
    UUID other = user("classes-other");

    UUID algorithms = course("Algorithms", "CSE301", "active", "Dr. Nadia", "Eng. Omar, Eng. Salma");
    UUID hidden = course("Hidden Course", "CSE999", "archived", "Dr. Hidden", null);

    enroll(student, algorithms, (short) 2, false);
    enroll(other, hidden, (short) 1, false);
    jdbc.sql("insert into course_admin (course_id, user_id, role_label) values (?, ?, ?)")
        .param(algorithms).param(admin).param("Class Leader").update();
    jdbc.sql("insert into course_announcement (course_id, author_id, title, body, is_important) values (?, ?, ?, ?, ?)")
        .param(algorithms).param(admin).param("Midterm Room").param("Hall B at 10:00 AM").param(true).update();

    UUID sheet = resource(algorithms, "sheet", "Graph Sheet 1");
    jdbc.sql("insert into resource_assignment values (?, now() + interval '2 days')")
        .param(sheet).update();

    mvc.perform(get(BASE)).andExpect(status().isUnauthorized());

    MockHttpSession session = login("classes-student");
    mvc.perform(get(BASE).session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(jsonPath("$.items[0].name").value("Algorithms"))
        .andExpect(jsonPath("$.items[0].code").value("CSE301"))
        .andExpect(jsonPath("$.items[0].lecturerName").value("Dr. Nadia"))
        .andExpect(jsonPath("$.items[0].teachingAssistants.length()").value(2))
        .andExpect(jsonPath("$.items[0].latestUpdate.kind").value("announcement"))
        .andExpect(jsonPath("$.items[0].nextDeadline.title").value("Graph Sheet 1"));

    mvc.perform(get(BASE + "/" + hidden).session(session)).andExpect(status().isNotFound());

    mvc.perform(get(BASE + "/" + algorithms).session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.course.groupNumber").value(2))
        .andExpect(jsonPath("$.admins[0].username").value("classes-admin"))
        .andExpect(jsonPath("$.announcements[0].title").value("Midterm Room"))
        .andExpect(jsonPath("$.recentActivity[0].title").value("Graph Sheet 1"))
        .andExpect(jsonPath("$.upcomingEvents[0].submissionStatus").value("unsubmitted"));

    String token = csrf(session);
    mvc.perform(
            patch(BASE + "/" + algorithms + "/pin")
                .session(session)
                .header("X-CSRF-TOKEN", token)
                .contentType("application/json")
                .content("{\"pinned\":true}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.isPinned").value(true));

    mvc.perform(get(BASE).session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].isPinned").value(true));
  }

  private MockHttpSession login(String username) throws Exception {
    var tokenResult = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
    MockHttpSession session = (MockHttpSession) tokenResult.getRequest().getSession(false);
    assertNotNull(session);
    String token = JsonPath.read(tokenResult.getResponse().getContentAsString(), "$.token");
    return (MockHttpSession)
        mvc.perform(
                post("/api/auth/login")
                    .session(session)
                    .header("X-CSRF-TOKEN", token)
                    .contentType("application/json")
                    .content(
                        "{\"email\":\""
                            + username
                            + "@example.test\",\"password\":\"test-password-only\"}"))
            .andExpect(status().isNoContent())
            .andReturn()
            .getRequest()
            .getSession(false);
  }

  private String csrf(MockHttpSession session) throws Exception {
    return JsonPath.read(
        mvc.perform(get("/api/auth/csrf").session(session))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString(),
        "$.token");
  }

  private UUID user(String username) {
    UUID id = UUID.randomUUID();
    String email = username + "@example.test";
    jdbc.sql(
            "insert into app_user (id, username, original_email, canonical_email) values (?, ?, ?, ?)")
        .param(id).param(username).param(email).param(email).update();
    jdbc.sql("insert into password_credential (user_id, password_hash) values (?, ?)")
        .param(id).param(passwords.encode("test-password-only")).update();
    jdbc.sql("insert into app_user_role (user_id, role_code) values (?, 'STUDENT')").param(id).update();
    return id;
  }

  private UUID course(
      String name, String code, String status, String lecturer, String teachingAssistants) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into course
              (id, name, code, academic_level, bylaws_year, semester, academic_year, status, description, lecturer_name, teaching_assistants)
            values (?, ?, ?, 3, 2023, 'Fall', '2026/2027', ?, 'Course syllabus and schedule.', ?, ?)
            """)
        .param(id).param(name).param(code).param(status).param(lecturer).param(teachingAssistants)
        .update();
    return id;
  }

  private void enroll(UUID user, UUID course, short groupNumber, boolean pinned) {
    jdbc.sql(
            "insert into student_course (user_id, course_id, group_number, is_pinned) values (?, ?, ?, ?)")
        .param(user).param(course).param(groupNumber).param(pinned).update();
  }

  private UUID resource(UUID course, String kind, String title) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            "insert into resource (id, course_id, kind, title, resource_url, submission_url) values (?, ?, ?, ?, ?, ?)")
        .param(id).param(course).param(kind).param(title)
        .param("https://example.test/resource").param("https://example.test/submission")
        .update();
    return id;
  }
}
