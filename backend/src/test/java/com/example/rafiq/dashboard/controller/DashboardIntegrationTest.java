package com.example.rafiq.dashboard.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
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
class DashboardIntegrationTest {
  private static final String DASHBOARD = "/api/v1/dashboard";
  private static final String CLASSES = "/api/v1/classes";

  @Autowired private MockMvc mvc;
  @Autowired private JdbcClient jdbc;
  @Autowired private PasswordEncoder passwords;

  @Test
  void studentCalendarGeneratesFromEnrolledClassesAndPersonalPlanner() throws Exception {
    UUID student = user("dash-student");
    UUID otherStudent = user("dash-other");
    UUID admin = user("dash-admin");
    UUID algorithms = course("Algorithms", "CSE301");
    UUID networks = course("Networks", "CSE334");
    enroll(student, algorithms);
    enroll(otherStudent, networks);
    makeAdmin(admin, algorithms);
    makeAdmin(admin, networks);

    MockHttpSession adminSession = login("dash-admin");
    String adminCsrf = csrf(adminSession);
    MockHttpSession studentSession = login("dash-student");
    String studentCsrf = csrf(studentSession);
    MockHttpSession otherSession = login("dash-other");

    ZoneId cairo = ZoneId.of("Africa/Cairo");
    LocalDate cairoToday = LocalDate.now(cairo);
    LocalDate lectureDay = cairoToday.plusDays(1);
    String scheduleBody =
        """
        {
          "title": "Algorithms Lecture",
          "location": "Hall A",
          "dayOfWeek": %d,
          "startTime": "09:00",
          "endTime": "10:30",
          "timezone": "Africa/Cairo",
          "validFrom": "%s",
          "validUntil": "%s"
        }
        """
            .formatted(
                lectureDay.getDayOfWeek().getValue(),
                cairoToday.minusDays(1),
                cairoToday.plusDays(14));

    var scheduleResult =
        mvc.perform(
                post(CLASSES + "/" + algorithms + "/lecture-schedules")
                    .session(adminSession)
                    .header("X-CSRF-TOKEN", adminCsrf)
                    .contentType("application/json")
                    .content(scheduleBody))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.title").value("Algorithms Lecture"))
            .andExpect(jsonPath("$.dayOfWeek").value(lectureDay.getDayOfWeek().getValue()))
            .andReturn();
    String scheduleId =
        JsonPath.read(scheduleResult.getResponse().getContentAsString(), "$.id");

    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    mvc.perform(
            post(CLASSES + "/" + algorithms + "/events")
                .session(adminSession)
                .header("X-CSRF-TOKEN", adminCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "kind": "exam",
                      "title": "Midterm Exam",
                      "description": "Chapters 1-4",
                      "location": "Hall B",
                      "startsAt": "%s",
                      "endsAt": "%s"
                    }
                    """
                        .formatted(now.plusDays(2), now.plusDays(2).plusHours(2))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.kind").value("exam"));

    mvc.perform(
            post(CLASSES + "/" + networks + "/events")
                .session(adminSession)
                .header("X-CSRF-TOKEN", adminCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "kind": "exam",
                      "title": "Networks Exam",
                      "startsAt": "%s"
                    }
                    """
                        .formatted(now.plusDays(2))))
        .andExpect(status().isCreated());

    mvc.perform(
            post(CLASSES + "/" + algorithms + "/assignments")
                .session(adminSession)
                .header("X-CSRF-TOKEN", adminCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "kind": "sheet",
                      "title": "Graph Sheet 1",
                      "resourceUrl": "https://example.test/graph-sheet.pdf",
                      "dueAt": "%s"
                    }
                    """
                        .formatted(now.plusDays(1))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.kind").value("sheet"))
        .andExpect(jsonPath("$.released").value(true));

    var taskResult =
        mvc.perform(
                post(DASHBOARD + "/tasks")
                    .session(studentSession)
                    .header("X-CSRF-TOKEN", studentCsrf)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "courseId": "%s",
                          "title": "Review graph notes",
                          "notes": "Focus on BFS and DFS",
                          "dueAt": "%s",
                          "priority": "high",
                          "estimatedMinutes": 45
                        }
                        """
                            .formatted(algorithms, now.plusDays(3))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("todo"))
            .andExpect(jsonPath("$.priority").value("high"))
            .andReturn();
    String taskId = JsonPath.read(taskResult.getResponse().getContentAsString(), "$.id");

    mvc.perform(
            post(DASHBOARD + "/study-sessions")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "courseId": "%s",
                      "taskId": "%s",
                      "title": "Graph practice",
                      "startsAt": "%s",
                      "endsAt": "%s"
                    }
                    """
                        .formatted(
                            algorithms,
                            taskId,
                            now.plusDays(4),
                            now.plusDays(4).plusHours(1))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.plannedMinutes").value(60))
        .andExpect(jsonPath("$.status").value("planned"));

    String from = now.minusHours(1).toString();
    String to = now.plusDays(10).toString();
    var calendarResult =
        mvc.perform(
                get(DASHBOARD + "/calendar")
                    .session(studentSession)
                    .param("from", from)
                    .param("to", to)
                    .param("types", "lecture,assignment,exam,task,study"))
            .andExpect(status().isOk())
            .andReturn();
    List<String> titles =
        JsonPath.read(calendarResult.getResponse().getContentAsString(), "$.items[*].title");
    List<String> types =
        JsonPath.read(calendarResult.getResponse().getContentAsString(), "$.items[*].type");
    assertTrue(titles.contains("Algorithms Lecture"));
    assertTrue(titles.contains("Graph Sheet 1"));
    assertTrue(titles.contains("Midterm Exam"));
    assertTrue(titles.contains("Review graph notes"));
    assertTrue(titles.contains("Graph practice"));
    assertFalse(titles.contains("Networks Exam"));
    assertTrue(types.containsAll(List.of("lecture", "assignment", "exam", "task", "study")));

    var lecturesOnly =
        mvc.perform(
                get(DASHBOARD + "/calendar")
                    .session(studentSession)
                    .param("from", from)
                    .param("to", to)
                    .param("types", "lecture"))
            .andExpect(status().isOk())
            .andReturn();
    List<String> lectureTypes =
        JsonPath.read(lecturesOnly.getResponse().getContentAsString(), "$.items[*].type");
    assertFalse(lectureTypes.isEmpty());
    assertTrue(lectureTypes.stream().allMatch("lecture"::equals));

    // Other student only sees events for their own enrolled class.
    var otherCalendar =
        mvc.perform(
                get(DASHBOARD + "/calendar")
                    .session(otherSession)
                    .param("from", from)
                    .param("to", to))
            .andExpect(status().isOk())
            .andReturn();
    List<String> otherTitles =
        JsonPath.read(otherCalendar.getResponse().getContentAsString(), "$.items[*].title");
    assertTrue(otherTitles.contains("Networks Exam"));
    assertFalse(otherTitles.contains("Midterm Exam"));
    assertFalse(otherTitles.contains("Review graph notes"));

    // Course-defined events are readable by enrolled students but only editable by admins.
    mvc.perform(get(CLASSES + "/" + algorithms + "/events").session(studentSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].title").value("Midterm Exam"));
    mvc.perform(
            post(CLASSES + "/" + algorithms + "/events")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{\"kind\":\"exam\",\"title\":\"Hacked\",\"startsAt\":\"" + now + "\"}"))
        .andExpect(status().isForbidden());
    mvc.perform(
            post(CLASSES + "/" + algorithms + "/assignments")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content(
                    "{\"kind\":\"sheet\",\"title\":\"Hacked\",\"dueAt\":\"" + now + "\"}"))
        .andExpect(status().isForbidden());

    // Schedule changes are reflected in the derived calendar.
    mvc.perform(
            patch(CLASSES + "/" + algorithms + "/lecture-schedules/" + scheduleId)
                .session(adminSession)
                .header("X-CSRF-TOKEN", adminCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "title": "Algorithms Lecture (moved)",
                      "startTime": "11:00",
                      "endTime": "12:30"
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("Algorithms Lecture (moved)"))
        .andExpect(jsonPath("$.startTime").value("11:00"));

    var movedCalendar =
        mvc.perform(
                get(DASHBOARD + "/calendar")
                    .session(studentSession)
                    .param("from", from)
                    .param("to", to)
                    .param("types", "lecture"))
            .andExpect(status().isOk())
            .andReturn();
    List<String> movedTitles =
        JsonPath.read(movedCalendar.getResponse().getContentAsString(), "$.items[*].title");
    assertTrue(movedTitles.contains("Algorithms Lecture (moved)"));
    assertFalse(movedTitles.contains("Algorithms Lecture"));

    // Invalid calendar queries are rejected cleanly.
    mvc.perform(
            get(DASHBOARD + "/calendar")
                .session(studentSession)
                .param("from", to)
                .param("to", from))
        .andExpect(status().isBadRequest());
    mvc.perform(
            get(DASHBOARD + "/calendar")
                .session(studentSession)
                .param("from", from)
                .param("to", to)
                .param("types", "unknown"))
        .andExpect(status().isBadRequest());

    // Students cannot read class definitions of classes they are not enrolled in.
    mvc.perform(get(CLASSES + "/" + algorithms + "/events").session(otherSession))
        .andExpect(status().isForbidden());
  }

  @Test
  void plannerOwnershipAndAdminPermissionsAreEnforcedOnServer() throws Exception {
    UUID student = user("owner-student");
    UUID other = user("owner-other");
    UUID admin = user("owner-admin");
    UUID algorithms = course("Algorithms", "CSE301");
    UUID networks = course("Networks", "CSE334");
    enroll(student, algorithms);
    enroll(other, networks);
    makeAdmin(admin, algorithms);

    MockHttpSession studentSession = login("owner-student");
    String studentCsrf = csrf(studentSession);
    MockHttpSession otherSession = login("owner-other");
    String otherCsrf = csrf(otherSession);
    MockHttpSession adminSession = login("owner-admin");
    String adminCsrf = csrf(adminSession);

    mvc.perform(get(DASHBOARD + "/overview")).andExpect(status().isUnauthorized());

    // Task creation and editing stay private to the owner.
    var taskResult =
        mvc.perform(
                post(DASHBOARD + "/tasks")
                    .session(studentSession)
                    .header("X-CSRF-TOKEN", studentCsrf)
                    .contentType("application/json")
                    .content(
                        """
                        {"title": "My private task", "notes": "Keep me", "priority": "normal"}
                        """))
            .andExpect(status().isCreated())
            .andReturn();
    String taskId = JsonPath.read(taskResult.getResponse().getContentAsString(), "$.id");

    mvc.perform(get(DASHBOARD + "/tasks").session(otherSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(0));
    mvc.perform(
            patch(DASHBOARD + "/tasks/" + taskId)
                .session(otherSession)
                .header("X-CSRF-TOKEN", otherCsrf)
                .contentType("application/json")
                .content("{\"status\":\"done\"}"))
        .andExpect(status().isNotFound());
    mvc.perform(
            delete(DASHBOARD + "/tasks/" + taskId)
                .session(otherSession)
                .header("X-CSRF-TOKEN", otherCsrf))
        .andExpect(status().isNotFound());

    mvc.perform(
            patch(DASHBOARD + "/tasks/" + taskId)
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{\"status\":\"done\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("done"))
        .andExpect(jsonPath("$.title").value("My private task"))
        .andExpect(jsonPath("$.notes").value("Keep me"));

    // Study sessions belong to the owner and cancelled sessions leave the calendar.
    OffsetDateTime sessionStart = OffsetDateTime.now(ZoneOffset.UTC).plusDays(1);
    var sessionResult =
        mvc.perform(
                post(DASHBOARD + "/study-sessions")
                    .session(studentSession)
                    .header("X-CSRF-TOKEN", studentCsrf)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "title": "Private study",
                          "startsAt": "%s",
                          "endsAt": "%s"
                        }
                        """
                            .formatted(sessionStart, sessionStart.plusMinutes(30))))
            .andExpect(status().isCreated())
            .andReturn();
    String sessionId = JsonPath.read(sessionResult.getResponse().getContentAsString(), "$.id");

    mvc.perform(
            patch(DASHBOARD + "/study-sessions/" + sessionId)
                .session(otherSession)
                .header("X-CSRF-TOKEN", otherCsrf)
                .contentType("application/json")
                .content("{\"status\":\"completed\"}"))
        .andExpect(status().isNotFound());
    mvc.perform(
            patch(DASHBOARD + "/study-sessions/" + sessionId)
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{\"status\":\"completed\",\"actualMinutes\":25}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("completed"))
        .andExpect(jsonPath("$.actualMinutes").value(25));

    mvc.perform(
            patch(DASHBOARD + "/study-sessions/" + sessionId)
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{\"status\":\"cancelled\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("cancelled"));

    var calendarAfterCancel =
        mvc.perform(
                get(DASHBOARD + "/calendar")
                    .session(studentSession)
                    .param("from", sessionStart.minusHours(1).toString())
                    .param("to", sessionStart.plusHours(2).toString()))
            .andExpect(status().isOk())
            .andReturn();
    List<String> cancelledTitles =
        JsonPath.read(calendarAfterCancel.getResponse().getContentAsString(), "$.items[*].title");
    assertFalse(cancelledTitles.contains("Private study"));

    // Only class admins can define class events, assignments, and lecture schedules.
    mvc.perform(
            post(CLASSES + "/" + algorithms + "/lecture-schedules")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "title": "Unauthorized",
                      "dayOfWeek": 1,
                      "startTime": "09:00",
                      "endTime": "10:00"
                    }
                    """))
        .andExpect(status().isForbidden());
    mvc.perform(
            post(CLASSES + "/" + networks + "/events")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{\"kind\":\"exam\",\"title\":\"No\",\"startsAt\":\"2026-01-01T10:00:00Z\"}"))
        .andExpect(status().isForbidden());

    var assignmentResult =
        mvc.perform(
                post(CLASSES + "/" + algorithms + "/assignments")
                    .session(adminSession)
                    .header("X-CSRF-TOKEN", adminCsrf)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "kind": "lab",
                          "title": "Admin Lab",
                          "dueAt": "2026-12-31T12:00:00Z",
                          "released": false
                        }
                        """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.released").value(false))
            .andReturn();
    String assignmentId =
        JsonPath.read(assignmentResult.getResponse().getContentAsString(), "$.id");

    // Unreleased assignments stay out of the student's calendar.
    var hiddenCalendar =
        mvc.perform(
                get(DASHBOARD + "/calendar")
                    .session(studentSession)
                    .param("from", "2026-12-01T00:00:00Z")
                    .param("to", "2027-01-10T00:00:00Z"))
            .andExpect(status().isOk())
            .andReturn();
    List<String> hiddenTitles =
        JsonPath.read(hiddenCalendar.getResponse().getContentAsString(), "$.items[*].title");
    assertFalse(hiddenTitles.contains("Admin Lab"));

    mvc.perform(get(CLASSES + "/" + networks + "/events").session(studentSession))
        .andExpect(status().isForbidden());

    mvc.perform(
            post(DASHBOARD + "/tasks")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content(
                    """
                    {"courseId": "%s", "title": "Not enrolled"}
                    """
                        .formatted(networks)))
        .andExpect(status().isBadRequest());
    mvc.perform(
            post(DASHBOARD + "/tasks")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{\"title\":\"   \"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void overviewAggregatesDeadlinesStudyMetricsAndRecommendations() throws Exception {
    UUID student = user("overview-student");
    UUID admin = user("overview-admin");
    UUID algorithms = course("Algorithms", "CSE301");
    enroll(student, algorithms);
    makeAdmin(admin, algorithms);

    MockHttpSession adminSession = login("overview-admin");
    String adminCsrf = csrf(adminSession);
    MockHttpSession studentSession = login("overview-student");
    String studentCsrf = csrf(studentSession);

    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    mvc.perform(
            post(CLASSES + "/" + algorithms + "/assignments")
                .session(adminSession)
                .header("X-CSRF-TOKEN", adminCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "kind": "sheet",
                      "title": "Past Due Sheet",
                      "dueAt": "%s"
                    }
                    """
                        .formatted(now.minusDays(1))))
        .andExpect(status().isCreated());
    mvc.perform(
            post(CLASSES + "/" + algorithms + "/assignments")
                .session(adminSession)
                .header("X-CSRF-TOKEN", adminCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "kind": "lab",
                      "title": "Due Soon Lab",
                      "dueAt": "%s"
                    }
                    """
                        .formatted(now.plusDays(1))))
        .andExpect(status().isCreated());
    mvc.perform(
            post(CLASSES + "/" + algorithms + "/events")
                .session(adminSession)
                .header("X-CSRF-TOKEN", adminCsrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "kind": "exam",
                      "title": "Upcoming Exam",
                      "startsAt": "%s"
                    }
                    """
                        .formatted(now.plusDays(3))))
        .andExpect(status().isCreated());

    OffsetDateTime todayStart =
        now.toLocalDate().atStartOfDay().atOffset(ZoneOffset.UTC);
    var studyResult =
        mvc.perform(
                post(DASHBOARD + "/study-sessions")
                    .session(studentSession)
                    .header("X-CSRF-TOKEN", studentCsrf)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "courseId": "%s",
                          "title": "Morning study",
                          "startsAt": "%s",
                          "plannedMinutes": 45
                        }
                        """
                            .formatted(algorithms, todayStart.plusMinutes(1))))
            .andExpect(status().isCreated())
            .andReturn();
    String studyId = JsonPath.read(studyResult.getResponse().getContentAsString(), "$.id");
    mvc.perform(
            patch(DASHBOARD + "/study-sessions/" + studyId)
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{\"status\":\"completed\",\"actualMinutes\":50}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.actualMinutes").value(50));

    mvc.perform(
            put(DASHBOARD + "/study-goal")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{\"weeklyMinutes\":600}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.weeklyMinutes").value(600));

    var overviewResult =
        mvc.perform(get(DASHBOARD + "/overview").session(studentSession))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.displayName").value("overview-student"))
            .andExpect(jsonPath("$.courses.length()").value(1))
            .andExpect(jsonPath("$.courses[0].name").value("Algorithms"))
            .andExpect(jsonPath("$.courses[0].health").value("at_risk"))
            .andExpect(jsonPath("$.study.weeklyGoalMinutes").value(600))
            .andReturn();
    String overviewBody = overviewResult.getResponse().getContentAsString();

    int todayMinutes = JsonPath.read(overviewBody, "$.study.todayMinutes");
    int weekMinutes = JsonPath.read(overviewBody, "$.study.weekMinutes");
    int streakDays = JsonPath.read(overviewBody, "$.study.streakDays");
    assertTrue(todayMinutes >= 50);
    assertTrue(weekMinutes >= 50);
    assertTrue(streakDays >= 1);

    List<String> recKinds = JsonPath.read(overviewBody, "$.recommendations[*].kind");
    assertTrue(recKinds.contains("overdue_assignment"));
    assertTrue(recKinds.contains("due_soon"));
    assertTrue(recKinds.contains("exam_prep"));

    List<String> upcomingTitles = JsonPath.read(overviewBody, "$.upcoming[*].title");
    assertTrue(upcomingTitles.contains("Due Soon Lab"));
    assertTrue(upcomingTitles.contains("Upcoming Exam"));
    List<String> deadlineTitles =
        JsonPath.read(overviewBody, "$.briefing.upcomingDeadlines[*].title");
    assertTrue(deadlineTitles.contains("Due Soon Lab"));
    assertTrue(deadlineTitles.contains("Upcoming Exam"));
    List<String> plannedTitles = JsonPath.read(overviewBody, "$.briefing.plannedSessions[*].title");
    // The study session was completed in the past for today, so it is not a planned future one.
    assertFalse(plannedTitles.contains("Morning study"));
    assertNotNull(overviewBody);

    mvc.perform(
            put(DASHBOARD + "/study-goal")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{\"weeklyMinutes\":20000}"))
        .andExpect(status().isBadRequest());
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
              (id, name, code, academic_level, bylaws_year, semester, academic_year, status, description, lecturer_name)
            values (?, ?, ?, 3, 2023, 'Fall', '2026/2027', 'active', 'Course description.', 'Dr. Test')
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

  private void makeAdmin(UUID user, UUID course) {
    jdbc.sql("insert into course_admin (course_id, user_id, role_label) values (?, ?, 'Class Admin')")
        .param(course)
        .param(user)
        .update();
  }
}
