package com.example.rafiq.planner.controller;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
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
class PlannerIntegrationTest {
  private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

  @Autowired private MockMvc mvc;
  @Autowired private JdbcClient jdbc;
  @Autowired private PasswordEncoder passwords;

  @Test
  void richLectureNotesEnforcePrivacySanitizeHtmlAndProvideLastTimeRecall() throws Exception {
    UUID leader = user("csed28-notes-leader");
    UUID student1 = user("student-notes-1");
    UUID student2 = user("student-notes-2");

    UUID dbCourse = course("Database Systems", "CSE310");
    makeCourseAdmin(leader, dbCourse);
    enroll(student1, dbCourse);
    enroll(student2, dbCourse);

    MockHttpSession leaderSession = login("csed28-notes-leader");
    String leaderCsrf = csrf(leaderSession);
    MockHttpSession s1Session = login("student-notes-1");
    String s1Csrf = csrf(s1Session);
    MockHttpSession s2Session = login("student-notes-2");

    LocalDate today = LocalDate.now(CAIRO);
    LocalDate targetDay = today.plusDays(2);
    int dow = targetDay.getDayOfWeek().getValue();

    var seriesRes =
        mvc.perform(
                post("/api/v1/courses/" + dbCourse + "/sessions")
                    .session(leaderSession)
                    .header("X-CSRF-TOKEN", leaderCsrf)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "sessionType": "section",
                          "title": "DB Section 1",
                          "dayOfWeek": %d,
                          "startTime": "10:00",
                          "endTime": "11:30",
                          "room": "Lab 4",
                          "validFrom": "%s"
                        }
                        """
                            .formatted(dow, today.minusDays(14))))
            .andExpect(status().isCreated())
            .andReturn();
    String dbSeriesId = JsonPath.read(seriesRes.getResponse().getContentAsString(), "$.id");

    // Student cannot write a public class note (403 Forbidden)
    mvc.perform(
            post("/api/v1/planner/notes")
                .session(s1Session)
                .header("X-CSRF-TOKEN", s1Csrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "courseId": "%s",
                      "visibility": "class",
                      "targetType": "series",
                      "targetId": "%s",
                      "title": "Fake leader note",
                      "contentHtml": "<p>Nope</p>",
                      "plainText": "Nope"
                    }
                    """
                        .formatted(dbCourse, dbSeriesId)))
        .andExpect(status().isForbidden());

    // Leader writes a public class note
    mvc.perform(
            post("/api/v1/planner/notes")
                .session(leaderSession)
                .header("X-CSRF-TOKEN", leaderCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "courseId": "%s",
                      "visibility": "class",
                      "targetType": "series",
                      "targetId": "%s",
                      "title": "Bring SQL cheat sheet",
                      "contentHtml": "<p>Quiz on joins</p>",
                      "plainText": "Quiz on joins"
                    }
                    """
                        .formatted(dbCourse, dbSeriesId)))
        .andExpect(status().isCreated());

    // Student 1 writes a private checklist note on previous week's occurrence (with XSS payload sanitized)
    var createdNote =
        mvc.perform(
                post("/api/v1/planner/notes")
                    .session(s1Session)
                    .header("X-CSRF-TOKEN", s1Csrf)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "courseId": "%s",
                          "visibility": "private",
                          "targetType": "occurrence",
                          "targetId": "%s",
                          "occurrenceDate": "%s",
                          "title": "Stopped at B+ trees slide 24",
                          "contentHtml": "<p onclick=\\"evil()\\">Homework Q1-Q4</p><script>alert(1)</script>",
                          "contentJson": "{\\"checklist\\":[{\\"id\\":\\"c1\\",\\"text\\":\\"Ask TA\\",\\"done\\":false}]}",
                          "plainText": "Stopped at B+ trees slide 24"
                        }
                        """
                            .formatted(dbCourse, dbSeriesId, targetDay.minusDays(7))))
            .andExpect(status().isCreated())
            .andReturn();
    String savedHtml = JsonPath.read(createdNote.getResponse().getContentAsString(), "$.contentHtml");
    assertFalse(savedHtml.contains("<script"));
    assertFalse(savedHtml.contains("onclick"));

    // Student 1 opens this week's occurrence -> gets leader's class note + "Last time" card!
    mvc.perform(
            get("/api/v1/planner/notes/bundle")
                .session(s1Session)
                .param("targetType", "occurrence")
                .param("targetId", dbSeriesId)
                .param("date", targetDay.toString())
                .param("courseId", dbCourse.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.classNotes[0].title").value("Bring SQL cheat sheet"))
        .andExpect(jsonPath("$.lastTimeNote.title").value("Stopped at B+ trees slide 24"));

    // Student 2 sees leader's class note, NEVER Student 1's private note!
    mvc.perform(
            get("/api/v1/planner/notes/bundle")
                .session(s2Session)
                .param("targetType", "occurrence")
                .param("targetId", dbSeriesId)
                .param("date", targetDay.minusDays(7).toString())
                .param("courseId", dbCourse.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.classNotes.length()").value(1))
        .andExpect(jsonPath("$.myNotes.length()").value(0));

    // Calendar decorates hasClassNote on the occurrence
    String winFrom = today.minusDays(1).atStartOfDay(CAIRO).toOffsetDateTime().toString();
    String winTo = today.plusDays(6).atStartOfDay(CAIRO).toOffsetDateTime().toString();
    var calRes =
        mvc.perform(
                get("/api/v1/planner/calendar")
                    .session(s1Session)
                    .param("from", winFrom)
                    .param("to", winTo))
            .andExpect(status().isOk())
            .andReturn();
    List<Boolean> classNoteFlags =
        JsonPath.read(
            calRes.getResponse().getContentAsString(),
            "$.events[?(@.title == 'DB Section 1')].hasClassNote");
    assertFalse(classNoteFlags.isEmpty());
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
        .param(id)
        .param(username)
        .param(email)
        .param(email)
        .update();
    jdbc.sql("insert into password_credential (user_id, password_hash) values (?, ?)")
        .param(id)
        .param(passwords.encode("test-password-only"))
        .update();
    jdbc.sql("insert into app_user_role (user_id, role_code) values (?, 'STUDENT')")
        .param(id)
        .update();
    return id;
  }

  private UUID course(String name, String code) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into course
              (id, name, code, academic_level, bylaws_year, semester, academic_year, status)
            values (?, ?, ?, 3, 2023, 'Spring', '2026/2027', 'active')
            """)
        .param(id)
        .param(name)
        .param(code)
        .update();
    return id;
  }

  private void enroll(UUID user, UUID course) {
    jdbc.sql("insert into student_course (user_id, course_id, group_number) values (?, ?, 1)")
        .param(user)
        .param(course)
        .update();
  }

  private void makeCourseAdmin(UUID user, UUID course) {
    jdbc.sql("insert into course_admin (course_id, user_id, role_label) values (?, ?, 'Class Admin')")
        .param(course)
        .param(user)
        .update();
  }
}
