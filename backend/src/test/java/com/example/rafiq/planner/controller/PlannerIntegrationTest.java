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
import java.time.OffsetDateTime;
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
  }

  @Test
  void personalTimetablesAndRepeatingRruleEventsExpandAndRespectSingleDateExceptions()
      throws Exception {
    user("student-rrule");
    MockHttpSession session = login("student-rrule");
    String csrfToken = csrf(session);

    var ttList =
        mvc.perform(get("/api/v1/planner/timetables").session(session))
            .andExpect(status().isOk())
            .andReturn();
    List<String> systemIds =
        JsonPath.read(ttList.getResponse().getContentAsString(), "$.items[?(@.system == true)].id");
    assertEquals(1, systemIds.size());

    mvc.perform(
            delete("/api/v1/planner/timetables/" + systemIds.get(0))
                .session(session)
                .header("X-CSRF-TOKEN", csrfToken))
        .andExpect(status().isBadRequest());

    var gymRes =
        mvc.perform(
                post("/api/v1/planner/timetables")
                    .session(session)
                    .header("X-CSRF-TOKEN", csrfToken)
                    .contentType("application/json")
                    .content(
                        "{\"name\":\"Gym\",\"color\":\"#0284c7\",\"kind\":\"custom\",\"allowOverlap\":false}"))
            .andExpect(status().isCreated())
            .andReturn();
    String gymId = JsonPath.read(gymRes.getResponse().getContentAsString(), "$.id");

    LocalDate seedDate = LocalDate.now(CAIRO).plusDays(1);
    OffsetDateTime startsAt = seedDate.atTime(17, 0).atZone(CAIRO).toOffsetDateTime();
    OffsetDateTime endsAt = seedDate.atTime(18, 0).atZone(CAIRO).toOffsetDateTime();

    var evRes =
        mvc.perform(
                post("/api/v1/planner/events")
                    .session(session)
                    .header("X-CSRF-TOKEN", csrfToken)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "timetableId": "%s",
                          "title": "Evening Workout",
                          "startsAt": "%s",
                          "endsAt": "%s",
                          "rrule": "FREQ=WEEKLY;INTERVAL=1"
                        }
                        """
                            .formatted(gymId, startsAt, endsAt)))
            .andExpect(status().isCreated())
            .andReturn();
    String eventId = JsonPath.read(evRes.getResponse().getContentAsString(), "$.id");

    String winFrom = seedDate.minusDays(1).atStartOfDay(CAIRO).toOffsetDateTime().toString();
    String winTo = seedDate.plusDays(10).atStartOfDay(CAIRO).toOffsetDateTime().toString();
    var calBefore =
        mvc.perform(
                get("/api/v1/planner/calendar")
                    .session(session)
                    .param("from", winFrom)
                    .param("to", winTo))
            .andExpect(status().isOk())
            .andReturn();
    List<String> workoutsBefore =
        JsonPath.read(
            calBefore.getResponse().getContentAsString(),
            "$.events[?(@.title == 'Evening Workout')].occurrenceKey");
    assertEquals(2, workoutsBefore.size());

    mvc.perform(
            post("/api/v1/planner/events/" + eventId + "/exceptions")
                .session(session)
                .header("X-CSRF-TOKEN", csrfToken)
                .contentType("application/json")
                .content(
                    "{\"originalDate\":\"" + seedDate.plusDays(7) + "\",\"action\":\"cancel\"}"))
        .andExpect(status().isCreated());

    var calAfter =
        mvc.perform(
                get("/api/v1/planner/calendar")
                    .session(session)
                    .param("from", winFrom)
                    .param("to", winTo))
            .andExpect(status().isOk())
            .andReturn();
    List<String> workoutsAfter =
        JsonPath.read(
            calAfter.getResponse().getContentAsString(),
            "$.events[?(@.title == 'Evening Workout')].occurrenceKey");
    assertEquals(1, workoutsAfter.size());
    assertTrue(workoutsAfter.get(0).endsWith(seedDate.toString()));
  }

  @Test
  void privateAttendanceSkipsAndUseThisTimeConvertFreedSlotWithoutAffectingPeers()
      throws Exception {
    UUID leader = user("leader-skip");
    UUID student1 = user("student-skip-1");
    UUID student2 = user("student-skip-2");
    user("outsider-skip");

    UUID netCourse = course("Computer Networks", "CSE331");
    makeCourseAdmin(leader, netCourse);
    enroll(student1, netCourse);
    enroll(student2, netCourse);

    MockHttpSession leaderSession = login("leader-skip");
    String leaderCsrf = csrf(leaderSession);
    MockHttpSession s1Session = login("student-skip-1");
    String s1Csrf = csrf(s1Session);
    MockHttpSession s2Session = login("student-skip-2");
    MockHttpSession outsiderSession = login("outsider-skip");
    String outsiderCsrf = csrf(outsiderSession);

    LocalDate today = LocalDate.now(CAIRO);
    LocalDate targetDay = today.plusDays(2);
    int dow = targetDay.getDayOfWeek().getValue();

    var seriesRes =
        mvc.perform(
                post("/api/v1/courses/" + netCourse + "/sessions")
                    .session(leaderSession)
                    .header("X-CSRF-TOKEN", leaderCsrf)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "sessionType": "section",
                          "title": "Networks Lab",
                          "dayOfWeek": %d,
                          "startTime": "12:00",
                          "endTime": "13:30",
                          "room": "Lab 2",
                          "validFrom": "%s"
                        }
                        """
                            .formatted(dow, today.minusDays(7))))
            .andExpect(status().isCreated())
            .andReturn();
    String seriesId = JsonPath.read(seriesRes.getResponse().getContentAsString(), "$.id");
    String occurrenceKey = "session:" + seriesId + ":" + targetDay;

    // Non-enrolled student cannot skip a course session (403)
    mvc.perform(
            post("/api/v1/planner/occurrences/" + occurrenceKey + "/override")
                .session(outsiderSession)
                .header("X-CSRF-TOKEN", outsiderCsrf)
                .contentType("application/json")
                .content("{\"scope\":\"occurrence\",\"action\":\"skip\"}"))
        .andExpect(status().isForbidden());

    // Student 1 skips & converts freed slot via /use-time
    mvc.perform(
            post("/api/v1/planner/occurrences/" + occurrenceKey + "/use-time")
                .session(s1Session)
                .header("X-CSRF-TOKEN", s1Csrf)
                .contentType("application/json")
                .content("{\"title\":\"Remote work standup\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.title").value("Remote work standup"));

    String winFrom = today.minusDays(1).atStartOfDay(CAIRO).toOffsetDateTime().toString();
    String winTo = today.plusDays(6).atStartOfDay(CAIRO).toOffsetDateTime().toString();

    var s1Cal =
        mvc.perform(
                get("/api/v1/planner/calendar")
                    .session(s1Session)
                    .param("from", winFrom)
                    .param("to", winTo))
            .andExpect(status().isOk())
            .andReturn();
    List<Boolean> s1Skipped =
        JsonPath.read(
            s1Cal.getResponse().getContentAsString(),
            "$.events[?(@.title == 'Networks Lab')].skipped");
    assertEquals(List.of(true), s1Skipped);

    // Peer Student 2 STILL sees Networks Lab as NOT skipped!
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
            "$.events[?(@.title == 'Networks Lab')].skipped");
    assertEquals(List.of(false), s2Skipped);
  }

  @Test
  void collisionEngineDetectsHardClashesAndSuppressesAcknowledgedPairs() throws Exception {
    UUID leader = user("leader-clash");
    UUID student = user("student-clash");
    UUID osCourse = course("Operating Systems", "CSE320");
    makeCourseAdmin(leader, osCourse);
    enroll(student, osCourse);

    MockHttpSession leaderSession = login("leader-clash");
    String leaderCsrf = csrf(leaderSession);
    MockHttpSession studentSession = login("student-clash");
    String studentCsrf = csrf(studentSession);

    LocalDate targetDay = LocalDate.now(CAIRO).plusDays(2);
    int dow = targetDay.getDayOfWeek().getValue();

    mvc.perform(
            post("/api/v1/courses/" + osCourse + "/sessions")
                .session(leaderSession)
                .header("X-CSRF-TOKEN", leaderCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "sessionType": "lecture",
                      "title": "OS Kernel Lecture",
                      "dayOfWeek": %d,
                      "startTime": "10:00",
                      "endTime": "11:30",
                      "room": "Hall 1",
                      "validFrom": "%s"
                    }
                    """
                        .formatted(dow, targetDay.minusDays(7))))
        .andExpect(status().isCreated());

    var ttList =
        mvc.perform(get("/api/v1/planner/timetables").session(studentSession))
            .andExpect(status().isOk())
            .andReturn();
    List<String> workTtIds =
        JsonPath.read(ttList.getResponse().getContentAsString(), "$.items[?(@.kind == 'work')].id");

    OffsetDateTime shiftStart = targetDay.atTime(10, 30).atZone(CAIRO).toOffsetDateTime();
    OffsetDateTime shiftEnd = targetDay.atTime(12, 0).atZone(CAIRO).toOffsetDateTime();
    mvc.perform(
            post("/api/v1/planner/events")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "timetableId": "%s",
                      "title": "Part-time Shift",
                      "startsAt": "%s",
                      "endsAt": "%s",
                      "flexibility": "fixed"
                    }
                    """
                        .formatted(workTtIds.get(0), shiftStart, shiftEnd)))
        .andExpect(status().isCreated());

    String winFrom = targetDay.minusDays(1).atStartOfDay(CAIRO).toOffsetDateTime().toString();
    String winTo = targetDay.plusDays(2).atStartOfDay(CAIRO).toOffsetDateTime().toString();

    var calBefore =
        mvc.perform(
                get("/api/v1/planner/calendar")
                    .session(studentSession)
                    .param("from", winFrom)
                    .param("to", winTo))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.collisions[0].severity").value("hard"))
            .andReturn();

    String keyA = JsonPath.read(calBefore.getResponse().getContentAsString(), "$.collisions[0].keyA");
    String keyB = JsonPath.read(calBefore.getResponse().getContentAsString(), "$.collisions[0].keyB");

    mvc.perform(
            post("/api/v1/planner/collisions/ack")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{\"keyA\":\"" + keyA + "\",\"keyB\":\"" + keyB + "\"}"))
        .andExpect(status().isNoContent());

    mvc.perform(
            get("/api/v1/planner/calendar")
                .session(studentSession)
                .param("from", winFrom)
                .param("to", winTo))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.collisions.length()").value(0));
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
