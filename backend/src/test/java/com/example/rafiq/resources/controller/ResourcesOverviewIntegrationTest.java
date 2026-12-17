package com.example.rafiq.resources.controller;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class ResourcesOverviewIntegrationTest {
  private static final String OVERVIEW_API = "/api/resources/overview";
  private static final String RESOURCES_API = "/api/resources";

  @Autowired private MockMvc mvc;
  @Autowired private JdbcClient jdbc;
  @Autowired private PasswordEncoder passwords;

  @Test
  void computesCourseCountsOverdueToDoNextDueAndPrivateResume() throws Exception {
    UUID student = createUser("overview-student", "STUDENT");
    UUID classmate = createUser("overview-classmate", "STUDENT");

    UUID networks = createCourse("CSE 331", "Computer Networks");
    UUID math = createCourse("MATH 204", "Mathematics II");
    UUID secretCourse = createCourse("CSE 999", "Secret Course");

    enroll(student, networks, "STUDENT");
    enroll(student, math, "STUDENT");
    enroll(classmate, networks, "STUDENT");
    enroll(classmate, secretCourse, "STUDENT");

    // Networks: 3 released lectures (student opened 2, classmate opened the 3rd) + 1 unreleased lecture
    UUID netLec1 = createResource(networks, "lecture", "Lecture 1", true, null);
    UUID netLec2 = createResource(networks, "lecture", "Lecture 2", true, null);
    UUID netLec3 = createResource(networks, "lecture", "Lecture 3", true, null);
    UUID netLecDraft = createResource(networks, "lecture", "Lecture 4 Draft", false, null);

    jdbc.sql(
            "insert into user_resource_progress (user_id, resource_id, current_page, total_pages, updated_at) "
                + "values (?, ?, 6, 20, now() - interval '1 hour')")
        .param(student)
        .param(netLec1)
        .update();
    jdbc.sql("insert into user_resource_progress (user_id, resource_id, current_page, is_finished) values (?, ?, 15, true)")
        .param(student).param(netLec2).update();
    jdbc.sql("insert into user_resource_progress (user_id, resource_id, current_page) values (?, ?, 3)")
        .param(classmate).param(netLec3).update();
    jdbc.sql("insert into user_resource_progress (user_id, resource_id, current_page) values (?, ?, 1)")
        .param(student).param(netLecDraft).update();

    // Networks sheets/labs:
    // - overdueSheet: overdue & unsubmitted -> counts in to-do & dueSoon (overdue=true), NOT nextDue
    // - dueSoonSheet: future (+2 days) & unsubmitted -> counts in to-do & is nextDue
    // - laterLab: future (+5 days) & unsubmitted -> counts in to-do
    // - submittedSheet: future (+1 day) & submitted -> excluded from to-do & nextDue
    // - doneLab: future (+1 day) & marked finished -> excluded from to-do & nextDue
    // - unreleasedSheet: future (+1 day) & unreleased -> excluded
    UUID overdueSheet = createResource(networks, "sheet", "Sheet 1", true, null);
    UUID dueSoonSheet = createResource(networks, "sheet", "Sheet 4", true, null);
    UUID laterLab = createResource(networks, "lab", "Lab 2", true, null);
    UUID submittedSheet = createResource(networks, "sheet", "Sheet 0", true, null);
    UUID doneLab = createResource(networks, "lab", "Lab 0", true, null);
    UUID unreleasedSheet = createResource(networks, "sheet", "Sheet Draft", false, null);

    setDeadlineDaysFromNow(overdueSheet, -2);
    setDeadlineDaysFromNow(dueSoonSheet, 2);
    setDeadlineDaysFromNow(laterLab, 5);
    setDeadlineDaysFromNow(submittedSheet, 1);
    setDeadlineDaysFromNow(doneLab, 1);
    setDeadlineDaysFromNow(unreleasedSheet, 1);

    jdbc.sql("insert into user_resource_progress (user_id, resource_id, submitted_at) values (?, ?, now())")
        .param(student).param(submittedSheet).update();
    jdbc.sql("insert into user_resource_progress (user_id, resource_id, is_finished) values (?, ?, true)")
        .param(student).param(doneLab).update();

    // Math: only an overdue sheet -> 1 to do, nextDue must be null ("No upcoming deadlines")
    UUID mathOverdue = createResource(math, "sheet", "Math Sheet 2", true, null);
    setDeadlineDaysFromNow(mathOverdue, -3);

    // Secret course resource must never leak
    UUID secretSheet = createResource(secretCourse, "sheet", "Hidden Sheet", true, null);
    setDeadlineDaysFromNow(secretSheet, 1);

    MockHttpSession session = login("overview-student@example.test");
    String csrf = csrf(session);

    // Store problem progress on dueSoonSheet via PUT /api/resources/{id}/progress
    mvc.perform(
            put(RESOURCES_API + "/{id}/progress", dueSoonSheet)
                .session(session)
                .header("X-CSRF-TOKEN", csrf)
                .contentType("application/json")
                .content("{\"currentProblem\":3,\"totalProblems\":8}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.position.kind").value("problem"))
        .andExpect(jsonPath("$.position.current").value(3))
        .andExpect(jsonPath("$.position.total").value(8))
        .andExpect(jsonPath("$.progressPercent").value(38));

    // Unenrolled progress write must fail with 404
    mvc.perform(
            put(RESOURCES_API + "/{id}/progress", secretSheet)
                .session(session)
                .header("X-CSRF-TOKEN", csrf)
                .contentType("application/json")
                .content("{\"currentProblem\":1}"))
        .andExpect(status().isNotFound());

    // Query full Overview via /api/resources/overview
    mvc.perform(get(OVERVIEW_API).session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.displayName").value("overview-student"))
        // Continuing: dueSoonSheet (problem 3 of 8) first, then netLec1 (page 6 of 20, 30%)
        .andExpect(jsonPath("$.continuing.length()").value(2))
        .andExpect(jsonPath("$.continuing[0].resource.title").value("Sheet 4"))
        .andExpect(jsonPath("$.continuing[0].position.kind").value("problem"))
        .andExpect(jsonPath("$.continuing[0].position.current").value(3))
        .andExpect(jsonPath("$.continuing[1].resource.title").value("Lecture 1"))
        .andExpect(jsonPath("$.continuing[1].position.kind").value("page"))
        .andExpect(jsonPath("$.continuing[1].progressPercent").value(30))
        // DueSoon: 2 overdue items first (mathOverdue -3d, overdueSheet -2d), then dueSoonSheet (+2d), laterLab (+5d)
        .andExpect(jsonPath("$.dueSoon.length()").value(4))
        .andExpect(jsonPath("$.dueSoon[0].resource.title").value("Math Sheet 2"))
        .andExpect(jsonPath("$.dueSoon[0].overdue").value(true))
        .andExpect(jsonPath("$.dueSoon[1].resource.title").value("Sheet 1"))
        .andExpect(jsonPath("$.dueSoon[1].overdue").value(true))
        .andExpect(jsonPath("$.dueSoon[2].resource.title").value("Sheet 4"))
        .andExpect(jsonPath("$.dueSoon[2].overdue").value(false))
        // Courses sorted by name: Computer Networks, Mathematics II
        .andExpect(jsonPath("$.courses.length()").value(2))
        .andExpect(jsonPath("$.courses[0].name").value("Computer Networks"))
        .andExpect(jsonPath("$.courses[0].lecturesOpened").value(2))
        .andExpect(jsonPath("$.courses[0].lecturesTotal").value(3))
        .andExpect(jsonPath("$.courses[0].sheetsLabsToDo").value(3))
        .andExpect(jsonPath("$.courses[0].nextDue.title").value("Sheet 4"))
        .andExpect(jsonPath("$.courses[1].name").value("Mathematics II"))
        .andExpect(jsonPath("$.courses[1].lecturesOpened").value(0))
        .andExpect(jsonPath("$.courses[1].lecturesTotal").value(0))
        .andExpect(jsonPath("$.courses[1].sheetsLabsToDo").value(1))
        .andExpect(jsonPath("$.courses[1].nextDue").doesNotExist());

    // Filtering by an enrolled courseId scopes sections to that course
    mvc.perform(get(OVERVIEW_API).session(session).param("courseId", math.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.courses.length()").value(1))
        .andExpect(jsonPath("$.courses[0].name").value("Mathematics II"))
        .andExpect(jsonPath("$.dueSoon.length()").value(1));

    // Filtering by an un-enrolled courseId returns empty sections (membership check)
    mvc.perform(get(OVERVIEW_API).session(session).param("courseId", secretCourse.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.courses").isEmpty())
        .andExpect(jsonPath("$.dueSoon").isEmpty())
        .andExpect(jsonPath("$.classUpdates").isEmpty());
  }

  @Test
  void enforcesClassmateHelpApprovalPermissionsOrderingAndOneVotePerStudent() throws Exception {
    UUID author = createUser("help-author", "STUDENT");
    UUID voter = createUser("help-voter", "STUDENT");
    UUID courseALeader = createUser("leader-a", "STUDENT");
    UUID courseBMod = createUser("mod-b", "STUDENT");

    UUID courseA = createCourse("CSE 331", "Computer Networks");
    UUID courseB = createCourse("MATH 204", "Mathematics II");

    enroll(author, courseA, "STUDENT");
    enroll(voter, courseA, "STUDENT");
    enroll(courseALeader, courseA, "CLASS_LEADER");
    enroll(courseBMod, courseB, "MODERATOR");

    UUID sheetDueSooner = createResource(courseA, "sheet", "Sheet 4", true, null);
    UUID sheetDueLater = createResource(courseA, "sheet", "Sheet 5", true, null);
    UUID lecture = createResource(courseA, "lecture", "Lecture 1", true, null);
    UUID courseBSheet = createResource(courseB, "sheet", "Math Sheet 1", true, null);

    setDeadlineDaysFromNow(sheetDueSooner, 2);
    setDeadlineDaysFromNow(sheetDueLater, 6);
    setDeadlineDaysFromNow(courseBSheet, 1);

    MockHttpSession authorSession = login("help-author@example.test");
    String authorCsrf = csrf(authorSession);

    // 1. Rejects missing graded-work confirmation
    mvc.perform(
            post(RESOURCES_API + "/classmate-help")
                .session(authorSession)
                .header("X-CSRF-TOKEN", authorCsrf)
                .contentType("application/json")
                .content(
                    "{\"resourceId\":\""
                        + sheetDueSooner
                        + "\",\"title\":\"Full answers\",\"category\":\"explanation\","
                        + "\"body\":\"Answers 1-5\",\"noGradedSolutionsConfirmed\":false}"))
        .andExpect(status().isBadRequest());

    // 2. Rejects linking to a lecture (must be sheet or lab)
    mvc.perform(
            post(RESOURCES_API + "/classmate-help")
                .session(authorSession)
                .header("X-CSRF-TOKEN", authorCsrf)
                .contentType("application/json")
                .content(
                    "{\"resourceId\":\""
                        + lecture
                        + "\",\"title\":\"Notes\",\"category\":\"explanation\","
                        + "\"body\":\"Concept summary\",\"noGradedSolutionsConfirmed\":true}"))
        .andExpect(status().isBadRequest());

    // 3. Rejects submitting to an unenrolled course
    mvc.perform(
            post(RESOURCES_API + "/classmate-help")
                .session(authorSession)
                .header("X-CSRF-TOKEN", authorCsrf)
                .contentType("application/json")
                .content(
                    "{\"resourceId\":\""
                        + courseBSheet
                        + "\",\"title\":\"Math tip\",\"category\":\"explanation\","
                        + "\"body\":\"Concept summary\",\"noGradedSolutionsConfirmed\":true}"))
        .andExpect(status().isForbidden());

    // 4. Submit 3 valid items in Course A (2 on sheetDueLater, 1 on sheetDueSooner) + 1 rejected item
    String helpLaterLessHelpfulId =
        submitHelp(authorSession, authorCsrf, sheetDueLater, "Older tip", "common-mistakes");
    String helpLaterMoreHelpfulId =
        submitHelp(authorSession, authorCsrf, sheetDueLater, "Popular worked example", "similar-example");
    String helpDueSoonerId =
        submitHelp(authorSession, authorCsrf, sheetDueSooner, "Subnet masks, step by step", "explanation");
    String helpToRejectId =
        submitHelp(authorSession, authorCsrf, sheetDueSooner, "Rejected item", "explanation");

    // Pending items must NOT appear in class overview for voters
    MockHttpSession voterSession = login("help-voter@example.test");
    mvc.perform(get(OVERVIEW_API).session(voterSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.classmateHelp").isEmpty())
        .andExpect(jsonPath("$.canModerateHelp").value(false));

    // Author CAN see their own pending items under scope=mine
    mvc.perform(get(OVERVIEW_API).session(authorSession).param("scope", "mine"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.classmateHelp.length()").value(4));

    // Normal student cannot approve
    String voterCsrf = csrf(voterSession);
    mvc.perform(
            patch(RESOURCES_API + "/classmate-help/{id}/moderation", helpDueSoonerId)
                .session(voterSession)
                .header("X-CSRF-TOKEN", voterCsrf)
                .contentType("application/json")
                .content("{\"status\":\"approved\"}"))
        .andExpect(status().isForbidden());

    // Moderator of Course B cannot approve an item in Course A
    MockHttpSession modBSession = login("mod-b@example.test");
    String modBCsrf = csrf(modBSession);
    mvc.perform(
            patch(RESOURCES_API + "/classmate-help/{id}/moderation", helpDueSoonerId)
                .session(modBSession)
                .header("X-CSRF-TOKEN", modBCsrf)
                .contentType("application/json")
                .content("{\"status\":\"approved\"}"))
        .andExpect(status().isForbidden());

    // Class leader of Course A sees pending queue and can approve / reject
    MockHttpSession leaderSession = login("leader-a@example.test");
    String leaderCsrf = csrf(leaderSession);
    mvc.perform(get(OVERVIEW_API).session(leaderSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canModerateHelp").value(true))
        .andExpect(jsonPath("$.pendingClassmateHelp.length()").value(4));

    moderate(leaderSession, leaderCsrf, helpLaterLessHelpfulId, "approved");
    moderate(leaderSession, leaderCsrf, helpLaterMoreHelpfulId, "approved");
    moderate(leaderSession, leaderCsrf, helpDueSoonerId, "approved");
    moderate(leaderSession, leaderCsrf, helpToRejectId, "rejected");

    // Vote "Helped me" on helpLaterMoreHelpfulId TWICE from the same voter -> count stays 1!
    mvc.perform(
            post(RESOURCES_API + "/classmate-help/{id}/helped", helpLaterMoreHelpfulId)
                .session(voterSession)
                .header("X-CSRF-TOKEN", voterCsrf))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.helpfulCount").value(1))
        .andExpect(jsonPath("$.viewerHelped").value(true));

    mvc.perform(
            post(RESOURCES_API + "/classmate-help/{id}/helped", helpLaterMoreHelpfulId)
                .session(voterSession)
                .header("X-CSRF-TOKEN", voterCsrf))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.helpfulCount").value(1))
        .andExpect(jsonPath("$.viewerHelped").value(true));

    // Second distinct student votes -> count becomes 2
    mvc.perform(
            post(RESOURCES_API + "/classmate-help/{id}/helped", helpLaterMoreHelpfulId)
                .session(authorSession)
                .header("X-CSRF-TOKEN", authorCsrf))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.helpfulCount").value(2));

    // Overview returns ONLY the 3 approved items, ordered:
    // 1) work due soon first (helpDueSoonerId, 0 votes, due in 2 days)
    // 2) then most helpful among sheetDueLater (helpLaterMoreHelpfulId, 2 votes, due in 6 days)
    // 3) then newest/remaining (helpLaterLessHelpfulId, 0 votes, due in 6 days)
    mvc.perform(get(OVERVIEW_API).session(voterSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.classmateHelp.length()").value(3))
        .andExpect(jsonPath("$.classmateHelp[0].id").value(helpDueSoonerId))
        .andExpect(jsonPath("$.classmateHelp[1].id").value(helpLaterMoreHelpfulId))
        .andExpect(jsonPath("$.classmateHelp[1].helpfulCount").value(2))
        .andExpect(jsonPath("$.classmateHelp[1].viewerHelped").value(true))
        .andExpect(jsonPath("$.classmateHelp[2].id").value(helpLaterLessHelpfulId))
        .andExpect(jsonPath("$.classmateHelp[2].viewerHelped").value(false));

    // Removing vote via DELETE drops count back to 1
    mvc.perform(
            delete(RESOURCES_API + "/classmate-help/{id}/helped", helpLaterMoreHelpfulId)
                .session(voterSession)
                .header("X-CSRF-TOKEN", voterCsrf))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.helpfulCount").value(1))
        .andExpect(jsonPath("$.viewerHelped").value(false));
  }

  private String submitHelp(
      MockHttpSession session, String csrf, UUID resourceId, String title, String category)
      throws Exception {
    String body =
        mvc.perform(
                post(RESOURCES_API + "/classmate-help")
                    .session(session)
                    .header("X-CSRF-TOKEN", csrf)
                    .contentType("application/json")
                    .content(
                        "{\"resourceId\":\""
                            + resourceId
                            + "\",\"title\":\""
                            + title
                            + "\",\"category\":\""
                            + category
                            + "\",\"body\":\"Step-by-step concept walkthrough\","
                            + "\"noGradedSolutionsConfirmed\":true}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("pending"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    return JsonPath.read(body, "$.id");
  }

  private void moderate(MockHttpSession session, String csrf, String helpId, String statusValue)
      throws Exception {
    mvc.perform(
            patch(RESOURCES_API + "/classmate-help/{id}/moderation", helpId)
                .session(session)
                .header("X-CSRF-TOKEN", csrf)
                .contentType("application/json")
                .content("{\"status\":\"" + statusValue + "\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(statusValue));
  }

  private MockHttpSession login(String email) throws Exception {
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
                    .content("{\"email\":\"" + email + "\",\"password\":\"test-password-only\"}"))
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

  private UUID createUser(String username, String globalRole) {
    UUID id = UUID.randomUUID();
    String email = username + "@example.test";
    jdbc.sql("insert into app_user (id, username, original_email, canonical_email) values (?, ?, ?, ?)")
        .param(id)
        .param(username)
        .param(email)
        .param(email)
        .update();
    jdbc.sql("insert into password_credential (user_id, password_hash) values (?, ?)")
        .param(id)
        .param(passwords.encode("test-password-only"))
        .update();
    jdbc.sql("insert into app_user_role (user_id, role_code) values (?, ?)")
        .param(id)
        .param(globalRole)
        .update();
    return id;
  }

  private UUID createCourse(String code, String name) {
    UUID id = UUID.randomUUID();
    jdbc.sql("insert into course (id, code, name) values (?, ?, ?)")
        .param(id)
        .param(code)
        .param(name)
        .update();
    return id;
  }

  private void enroll(UUID userId, UUID courseId, String memberRole) {
    jdbc.sql("insert into student_course (user_id, course_id, member_role) values (?, ?, ?)")
        .param(userId)
        .param(courseId)
        .param(memberRole)
        .update();
  }

  private UUID createResource(
      UUID courseId, String kind, String title, boolean released, UUID ownerUserId) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            "insert into resource (id, course_id, kind, title, resource_url, submission_url, is_released, owner_user_id) "
                + "values (?, ?, ?, ?, ?, ?, ?, ?)")
        .param(id)
        .param(courseId)
        .param(kind)
        .param(title)
        .param("https://example.test/resource")
        .param("https://example.test/submission")
        .param(released)
        .param(ownerUserId)
        .update();
    return id;
  }

  private void setDeadlineDaysFromNow(UUID resourceId, int daysOffset) {
    jdbc.sql("insert into resource_assignment (resource_id, due_at) values (?, now() + (? * interval '1 day'))")
        .param(resourceId)
        .param(daysOffset)
        .update();
  }
}
