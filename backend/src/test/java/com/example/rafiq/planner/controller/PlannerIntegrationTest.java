package com.example.rafiq.planner.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
  void crossClassSubscriptionLeaderAutomationPrivateSkipsNotesCollisionsAndIcsWorkEndToEnd()
      throws Exception {
    UUID leaderA = user("csed28-leader");
    UUID leaderB = user("csed27-leader");
    UUID student1 = user("student-mix");
    UUID student2 = user("student-peer");

    UUID dbCourse = course("Database Systems", "CSE310");
    UUID osCourse = course("Operating Systems", "CSE320");
    makeCourseAdmin(leaderA, dbCourse);
    makeCourseAdmin(leaderB, osCourse);

    // Student 1 subscribes per course across TWO academic classes (CSED 28 + CSED 27)
    enroll(student1, dbCourse);
    enroll(student1, osCourse);
    enroll(student2, dbCourse);

    MockHttpSession leaderASession = login("csed28-leader");
    String leaderACsrf = csrf(leaderASession);
    MockHttpSession leaderBSession = login("csed27-leader");
    String leaderBCsrf = csrf(leaderBSession);
    MockHttpSession s1Session = login("student-mix");
    String s1Csrf = csrf(s1Session);
    MockHttpSession s2Session = login("student-peer");
    String s2Csrf = csrf(s2Session);

    // 1. Leader A creates CSED 28 academic class, attaches Database, sets term
    var classARes =
        mvc.perform(
                post("/api/v1/academic-classes")
                    .session(leaderASession)
                    .header("X-CSRF-TOKEN", leaderACsrf)
                    .contentType("application/json")
                    .content("{\"name\":\"CSED 28\",\"faculty\":\"Engineering\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("CSED 28"))
            .andReturn();
    String classAId = JsonPath.read(classARes.getResponse().getContentAsString(), "$.id");

    mvc.perform(
            post("/api/v1/academic-classes/" + classAId + "/courses")
                .session(leaderASession)
                .header("X-CSRF-TOKEN", leaderACsrf)
                .contentType("application/json")
                .content("{\"courseId\":\"" + dbCourse + "\"}"))
        .andExpect(status().isOk());

    // Leader B cannot touch Class A!
    mvc.perform(
            post("/api/v1/academic-classes/" + classAId + "/terms")
                .session(leaderBSession)
                .header("X-CSRF-TOKEN", leaderBCsrf)
                .contentType("application/json")
                .content(
                    "{\"name\":\"Hacked\",\"startsOn\":\"2026-01-01\",\"endsOn\":\"2026-06-01\"}"))
        .andExpect(status().isForbidden());

    // Leader B creates CSED 27 and attaches OS
    var classBRes =
        mvc.perform(
                post("/api/v1/academic-classes")
                    .session(leaderBSession)
                    .header("X-CSRF-TOKEN", leaderBCsrf)
                    .contentType("application/json")
                    .content("{\"name\":\"CSED 27\",\"faculty\":\"Engineering\"}"))
            .andExpect(status().isCreated())
            .andReturn();
    String classBId = JsonPath.read(classBRes.getResponse().getContentAsString(), "$.id");
    mvc.perform(
            post("/api/v1/academic-classes/" + classBId + "/courses")
                .session(leaderBSession)
                .header("X-CSRF-TOKEN", leaderBCsrf)
                .contentType("application/json")
                .content("{\"courseId\":\"" + osCourse + "\"}"))
        .andExpect(status().isOk());

    LocalDate today = LocalDate.now(CAIRO);
    LocalDate targetDay = today.plusDays(2);
    int dow = targetDay.getDayOfWeek().getValue();

    // 2. Leader A imports CSV draft section & publishes it; Leader B creates OS lecture
    mvc.perform(
            post("/api/v1/courses/" + dbCourse + "/sessions/import")
                .session(leaderASession)
                .header("X-CSRF-TOKEN", leaderACsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "text": "section, DB Section 1, %d, 10:00, 11:30, Lab 4, Eng. Sara, all",
                      "validFrom": "%s"
                    }
                    """
                        .formatted(dow, today.minusDays(14))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.createdCount").value(1));

    // Draft is NOT visible to students before publish
    String winFrom = today.minusDays(1).atStartOfDay(CAIRO).toOffsetDateTime().toString();
    String winTo = today.plusDays(6).atStartOfDay(CAIRO).toOffsetDateTime().toString();
    var beforePublish =
        mvc.perform(
                get("/api/v1/planner/calendar")
                    .session(s1Session)
                    .param("from", winFrom)
                    .param("to", winTo))
            .andExpect(status().isOk())
            .andReturn();
    List<String> titlesBefore =
        JsonPath.read(beforePublish.getResponse().getContentAsString(), "$.events[*].title");
    assertFalse(titlesBefore.contains("DB Section 1"));

    mvc.perform(
            post("/api/v1/courses/" + dbCourse + "/sessions/publish")
                .session(leaderASession)
                .header("X-CSRF-TOKEN", leaderACsrf))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.publishedCount").value(1));

    mvc.perform(
            post("/api/v1/courses/" + osCourse + "/sessions")
                .session(leaderBSession)
                .header("X-CSRF-TOKEN", leaderBCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "sessionType": "lecture",
                      "title": "OS Kernel Lecture",
                      "dayOfWeek": %d,
                      "startTime": "10:30",
                      "endTime": "12:00",
                      "room": "Hall 1",
                      "validFrom": "%s"
                    }
                    """
                        .formatted(dow, today.minusDays(7))))
        .andExpect(status().isCreated());

    // 3. Student 1 sees BOTH classes' courses in one planner + automatic HARD collision detection!
    var calRes =
        mvc.perform(
                get("/api/v1/planner/calendar")
                    .session(s1Session)
                    .param("from", winFrom)
                    .param("to", winTo))
            .andExpect(status().isOk())
            .andReturn();
    String calJson = calRes.getResponse().getContentAsString();
    List<String> classNames = JsonPath.read(calJson, "$.events[*].className");
    assertTrue(classNames.contains("CSED 28"));
    assertTrue(classNames.contains("CSED 27"));
    List<String> severities = JsonPath.read(calJson, "$.collisions[*].severity");
    assertTrue(severities.contains("hard"));

    List<String> dbKeys =
        JsonPath.read(
            calJson, "$.events[?(@.title == 'DB Section 1')].occurrenceKey");
    assertFalse(dbKeys.isEmpty());
    String dbOccurrenceKey = dbKeys.get(0);
    String dbSeriesId = dbOccurrenceKey.split(":")[1];

    // 4. Notes privacy & "Last time" card:
    // Student cannot write a public class note (403)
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

    // Leader writes a class note; Student 1 writes a private note on previous week + this week
    mvc.perform(
            post("/api/v1/planner/notes")
                .session(leaderASession)
                .header("X-CSRF-TOKEN", leaderACsrf)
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
                      "contentHtml": "<p>Homework Q1-Q4</p>",
                      "contentJson": "{\\"checklist\\":[{\\"id\\":\\"c1\\",\\"text\\":\\"Ask TA\\",\\"done\\":false}]}",
                      "plainText": "Stopped at B+ trees slide 24"
                    }
                    """
                        .formatted(dbCourse, dbSeriesId, targetDay.minusDays(7))))
        .andExpect(status().isCreated());

    // Student 1 sees both class note and "Last time" note!
    mvc.perform(
            get("/api/v1/planner/notes/bundle")
                .session(s1Session)
                .param("targetType", "occurrence")
                .param("targetId", dbSeriesId)
                .param("date", targetDay.toString())
                .param("courseId", dbCourse.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.classNotes[0].title").value("Bring SQL cheat sheet"))
        .andExpect(
            jsonPath("$.lastTimeNote.title").value("Stopped at B+ trees slide 24"));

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

    // 5. Private Skip + "Use this time" conversion -> resolves clash privately!
    mvc.perform(
            post("/api/v1/planner/occurrences/" + dbOccurrenceKey + "/use-time")
                .session(s1Session)
                .header("X-CSRF-TOKEN", s1Csrf)
                .contentType("application/json")
                .content("{\"title\":\"Remote work standup\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.title").value("Remote work standup"));

    // Student 2's calendar STILL shows DB Section 1 as NOT skipped (100% private)!
    var s2Cal =
        mvc.perform(
                get("/api/v1/planner/calendar")
                    .session(s2Session)
                    .param("from", winFrom)
                    .param("to", winTo))
            .andExpect(status().isOk())
            .andReturn();
    List<Boolean> s2Skipped =
        JsonPath.read(
            s2Cal.getResponse().getContentAsString(),
            "$.events[?(@.title == 'DB Section 1')].skipped");
    assertEquals(List.of(false), s2Skipped);

    // 6. Unauthenticated ICS feed works via secret token
    String icsPath = JsonPath.read(calJson, "$.timetables[0].icsPath");
    var icsRes = mvc.perform(get(icsPath)).andExpect(status().isOk()).andReturn();
    assertTrue(icsRes.getResponse().getContentAsString().contains("BEGIN:VCALENDAR"));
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
    jdbc.sql(
            "insert into student_course (user_id, course_id, group_number, class_role) values (?, ?, 1, 'LEADER')")
        .param(user)
        .param(course)
        .update();
  }
}
