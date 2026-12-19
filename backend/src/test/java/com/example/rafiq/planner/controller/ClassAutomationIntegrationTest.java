package com.example.rafiq.planner.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
class ClassAutomationIntegrationTest {
  private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

  @Autowired private MockMvc mvc;
  @Autowired private JdbcClient jdbc;
  @Autowired private PasswordEncoder passwords;

  @Test
  void leaderManagesAcademicClassTermsBlackoutsDraftImportExceptionsConflictsAndPublish()
      throws Exception {
    UUID leaderA = user("leader-csed28");
    UUID coLeader = user("coleader-csed28");
    UUID leaderB = user("leader-csed27");
    UUID student = user("student-csed28");

    UUID dbCourse = course("Database Systems", "CSE310");
    UUID archCourse = course("Computer Architecture", "CSE312");
    UUID otherCourse = course("Signals", "EEC210");
    makeClassLeader(leaderA, dbCourse);
    makeClassLeader(leaderA, archCourse);
    makeClassLeader(leaderB, otherCourse);
    enroll(student, dbCourse);

    MockHttpSession leaderASession = login("leader-csed28");
    String leaderACsrf = csrf(leaderASession);
    MockHttpSession coLeaderSession = login("coleader-csed28");
    String coLeaderCsrf = csrf(coLeaderSession);
    MockHttpSession leaderBSession = login("leader-csed27");
    String leaderBCsrf = csrf(leaderBSession);
    MockHttpSession studentSession = login("student-csed28");

    // 1. Leader A creates academic class CSED 28, attaches courses, and appoints a co-leader
    var classRes =
        mvc.perform(
                post("/api/v1/academic-classes")
                    .session(leaderASession)
                    .header("X-CSRF-TOKEN", leaderACsrf)
                    .contentType("application/json")
                    .content("{\"name\":\"CSED 28\",\"faculty\":\"Engineering\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("CSED 28"))
            .andReturn();
    String classId = JsonPath.read(classRes.getResponse().getContentAsString(), "$.id");

    mvc.perform(
            post("/api/v1/academic-classes/" + classId + "/courses")
                .session(leaderASession)
                .header("X-CSRF-TOKEN", leaderACsrf)
                .contentType("application/json")
                .content("{\"courseId\":\"" + dbCourse + "\"}"))
        .andExpect(status().isOk());
    mvc.perform(
            post("/api/v1/academic-classes/" + classId + "/courses")
                .session(leaderASession)
                .header("X-CSRF-TOKEN", leaderACsrf)
                .contentType("application/json")
                .content("{\"courseId\":\"" + archCourse + "\"}"))
        .andExpect(status().isOk());

    mvc.perform(
            post("/api/v1/academic-classes/" + classId + "/leaders")
                .session(leaderASession)
                .header("X-CSRF-TOKEN", leaderACsrf)
                .contentType("application/json")
                .content(
                    "{\"usernameOrEmail\":\"coleader-csed28\",\"role\":\"CO_LEADER\"}"))
        .andExpect(status().isOk());

    // Leader B of another class is forbidden from touching CSED 28
    mvc.perform(
            post("/api/v1/academic-classes/" + classId + "/terms")
                .session(leaderBSession)
                .header("X-CSRF-TOKEN", leaderBCsrf)
                .contentType("application/json")
                .content(
                    "{\"name\":\"Unauthorized\",\"startsOn\":\"2026-02-01\",\"endsOn\":\"2026-06-01\"}"))
        .andExpect(status().isForbidden());

    // 2. Co-leader automatically manages CSED 28 term, blackouts, and courses!
    LocalDate today = LocalDate.now(CAIRO);
    var termRes =
        mvc.perform(
                post("/api/v1/academic-classes/" + classId + "/terms")
                    .session(coLeaderSession)
                    .header("X-CSRF-TOKEN", coLeaderCsrf)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "name": "Spring 2027",
                          "startsOn": "%s",
                          "endsOn": "%s",
                          "weekStartDay": 6
                        }
                        """
                            .formatted(today.minusDays(7), today.plusDays(90))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.weekStartDay").value(6))
            .andReturn();
    String termId = JsonPath.read(termRes.getResponse().getContentAsString(), "$.id");

    mvc.perform(
            post("/api/v1/academic-classes/" + classId + "/terms/" + termId + "/blackouts")
                .session(coLeaderSession)
                .header("X-CSRF-TOKEN", coLeaderCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "fromDate": "%s",
                      "toDate": "%s",
                      "kind": "holiday",
                      "label": "National Holiday"
                    }
                    """
                        .formatted(today.plusDays(21), today.plusDays(21))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.kind").value("holiday"));

    // 3. Bulk CSV import creates draft series; student cannot see drafts before publish
    LocalDate slotDay = today.plusDays(2);
    int dow = slotDay.getDayOfWeek().getValue();
    var importRes =
        mvc.perform(
                post("/api/v1/courses/" + dbCourse + "/sessions/import")
                    .session(coLeaderSession)
                    .header("X-CSRF-TOKEN", coLeaderCsrf)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "text": "section, DB Section, %d, 10:00, 11:30, Lab 3, Eng. Sara, all",
                          "validFrom": "%s"
                        }
                        """
                            .formatted(dow, today.minusDays(3))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.createdCount").value(1))
            .andReturn();
    String seriesId =
        JsonPath.read(importRes.getResponse().getContentAsString(), "$.drafts[0].id");

    mvc.perform(get("/api/v1/courses/" + dbCourse + "/sessions").session(studentSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(0));

    // Preview as student shows drafts to the leader
    var previewRes =
        mvc.perform(
                get("/api/v1/academic-classes/" + classId + "/schedule/preview")
                    .session(leaderASession))
            .andExpect(status().isOk())
            .andReturn();
    List<String> previewTitles =
        JsonPath.read(previewRes.getResponse().getContentAsString(), "$.items[*].title");
    assertTrue(previewTitles.contains("DB Section"));

    // Create overlapping slot in the same room on Architecture -> conflict detector flags double-booked room!
    mvc.perform(
            post("/api/v1/courses/" + archCourse + "/sessions")
                .session(leaderASession)
                .header("X-CSRF-TOKEN", leaderACsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "sessionType": "lab",
                      "title": "Arch Lab",
                      "dayOfWeek": %d,
                      "startTime": "10:30",
                      "endTime": "12:00",
                      "room": "Lab 3",
                      "validFrom": "%s"
                    }
                    """
                        .formatted(dow, today.minusDays(3))))
        .andExpect(status().isCreated());

    mvc.perform(
            get("/api/v1/academic-classes/" + classId + "/schedule/conflicts")
                .session(leaderASession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].kind").value("room_double_booked"));

    // Publish drafts, mid-term versioned update, and one-date exception
    mvc.perform(
            post("/api/v1/academic-classes/" + classId + "/schedule/publish")
                .session(leaderASession)
                .header("X-CSRF-TOKEN", leaderACsrf))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.publishedCount").value(1));

    mvc.perform(get("/api/v1/courses/" + dbCourse + "/sessions").session(studentSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(1));

    mvc.perform(
            patch("/api/v1/courses/" + dbCourse + "/sessions/" + seriesId)
                .session(leaderASession)
                .header("X-CSRF-TOKEN", leaderACsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "room": "Lab 5",
                      "effectiveFrom": "%s"
                    }
                    """
                        .formatted(today.plusDays(14))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.version").value(2));

    mvc.perform(
            post("/api/v1/courses/" + dbCourse + "/sessions/" + seriesId + "/exceptions")
                .session(leaderASession)
                .header("X-CSRF-TOKEN", leaderACsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "originalDate": "%s",
                      "action": "modify",
                      "newRoom": "Auditorium 1",
                      "reason": "Extra seats"
                    }
                    """
                        .formatted(slotDay)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.action").value("modify"));

    assertFalse(seriesId.isBlank());
    assertEquals(36, seriesId.length());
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

  private void makeClassLeader(UUID user, UUID course) {
    jdbc.sql(
            "insert into student_course (user_id, course_id, group_number, class_role) values (?, ?, 1, 'LEADER')")
        .param(user)
        .param(course)
        .update();
  }
}
