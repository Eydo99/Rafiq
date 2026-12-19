package com.example.rafiq.classes.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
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

  @Test
  void studentCanRequestToJoinClassAndAwaitLeaderApprovalWithoutDuplicateRows() throws Exception {
    UUID student = user("join-student");
    UUID admin = user("join-admin");

    UUID networks = course("Computer Networks", "CSE334", "active", "Dr. Karim", "Eng. Huda");
    UUID archived = course("Old Course", "CSE100", "archived", "Dr. Old", null);
    jdbc.sql(
            "insert into student_course (user_id, course_id, group_number, class_role) values (?, ?, 1, 'LEADER')")
        .param(admin).param(networks).update();

    MockHttpSession studentSession = login("join-student");
    String studentCsrf = csrf(studentSession);

    mvc.perform(get(BASE + "/catalog").session(studentSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(jsonPath("$.items[0].id").value(networks.toString()))
        .andExpect(jsonPath("$.items[0].enrollmentStatus").value("none"));

    mvc.perform(
            post(BASE + "/" + archived + "/enrollment-requests")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{}"))
        .andExpect(status().isBadRequest());

    var requestResult =
        mvc.perform(
                post(BASE + "/" + networks + "/enrollment-requests")
                    .session(studentSession)
                    .header("X-CSRF-TOKEN", studentCsrf)
                    .contentType("application/json")
                    .content("{\"note\":\"Group 1\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("pending"))
            .andExpect(jsonPath("$.courseId").value(networks.toString()))
            .andReturn();

    String requestId = JsonPath.read(requestResult.getResponse().getContentAsString(), "$.id");

    // Duplicate pending request is rejected and does not create a second row.
    mvc.perform(
            post(BASE + "/" + networks + "/enrollment-requests")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{}"))
        .andExpect(status().isConflict());

    // Pending student does not yet have workspace access.
    mvc.perform(get(BASE + "/" + networks).session(studentSession))
        .andExpect(status().isNotFound());
    mvc.perform(get(BASE + "/catalog").session(studentSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].enrollmentStatus").value("pending"))
        .andExpect(jsonPath("$.items[0].requestId").value(requestId));

    // Regular student cannot list or approve requests.
    mvc.perform(get(BASE + "/enrollment-requests/pending").session(studentSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canManage").value(false))
        .andExpect(jsonPath("$.items.length()").value(0));
    mvc.perform(
            patch(BASE + "/enrollment-requests/" + requestId)
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{\"decision\":\"approved\"}"))
        .andExpect(status().isForbidden());

    // A platform ADMIN without a class role cannot list or approve class requests.
    UUID platformAdmin = user("join-platform-admin");
    jdbc.sql("insert into app_user_role (user_id, role_code) values (?, 'ADMIN')")
        .param(platformAdmin)
        .update();
    // A platform administrator without a class role cannot review enrollment requests.
    var platformAdminAccount =
        new com.example.rafiq.auth.service.account.AuthenticatedAccount(
            platformAdmin, "join-platform-admin", java.util.Set.of("ADMIN"));
    var platformAdminAuthentication =
        UsernamePasswordAuthenticationToken.authenticated(
            platformAdminAccount,
            null,
            List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    mvc.perform(
            get(BASE + "/enrollment-requests/pending")
                .with(
                    SecurityMockMvcRequestPostProcessors.authentication(
                        platformAdminAuthentication)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canManage").value(false))
        .andExpect(jsonPath("$.items.length()").value(0));
    mvc.perform(
            patch(BASE + "/enrollment-requests/" + requestId)
                .with(
                    SecurityMockMvcRequestPostProcessors.authentication(
                        platformAdminAuthentication))
                .with(SecurityMockMvcRequestPostProcessors.csrf())
                .contentType("application/json")
                .content("{\"decision\":\"approved\"}"))
        .andExpect(status().isForbidden());

    // The class leader sees and approves the pending request.
    MockHttpSession adminSession = login("join-admin");
    String adminCsrf = csrf(adminSession);
    mvc.perform(get(BASE + "/enrollment-requests/pending").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canManage").value(true))
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(jsonPath("$.items[0].username").value("join-student"));

    mvc.perform(
            patch(BASE + "/enrollment-requests/" + requestId)
                .session(adminSession)
                .header("X-CSRF-TOKEN", adminCsrf)
                .contentType("application/json")
                .content("{\"decision\":\"approved\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("approved"));

    // Student is now enrolled once and can access the class workspace.
    Integer enrollmentCount =
        jdbc.sql("select count(*) from student_course where user_id = ? and course_id = ?")
            .param(student).param(networks).query(Integer.class).single();
    assertEquals(1, enrollmentCount);

    mvc.perform(get(BASE).session(studentSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(jsonPath("$.items[0].name").value("Computer Networks"));
    mvc.perform(get(BASE + "/" + networks).session(studentSession)).andExpect(status().isOk());

    // Cannot request enrollment again after approval.
    mvc.perform(
            post(BASE + "/" + networks + "/enrollment-requests")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{}"))
        .andExpect(status().isConflict());
  }

  @Test
  void studentCanCancelPendingRequestAndReRequestAfterRejection() throws Exception {
    UUID student = user("cancel-student");
    UUID admin = user("cancel-admin");
    UUID compilers = course("Compilers", "CSE421", "active", "Dr. Omar", null);
    jdbc.sql(
            "insert into student_course (user_id, course_id, group_number, class_role) values (?, ?, 1, 'LEADER')")
        .param(admin).param(compilers).update();

    MockHttpSession studentSession = login("cancel-student");
    String studentCsrf = csrf(studentSession);

    var first =
        mvc.perform(
                post(BASE + "/" + compilers + "/enrollment-requests")
                    .session(studentSession)
                    .header("X-CSRF-TOKEN", studentCsrf)
                    .contentType("application/json")
                    .content("{}"))
            .andExpect(status().isCreated())
            .andReturn();
    String firstId = JsonPath.read(first.getResponse().getContentAsString(), "$.id");

    mvc.perform(
            delete(BASE + "/enrollment-requests/" + firstId)
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf))
        .andExpect(status().isNoContent());

    var second =
        mvc.perform(
                post(BASE + "/" + compilers + "/enrollment-requests")
                    .session(studentSession)
                    .header("X-CSRF-TOKEN", studentCsrf)
                    .contentType("application/json")
                    .content("{}"))
            .andExpect(status().isCreated())
            .andReturn();
    String secondId = JsonPath.read(second.getResponse().getContentAsString(), "$.id");

    MockHttpSession adminSession = login("cancel-admin");
    String adminCsrf = csrf(adminSession);
    mvc.perform(
            patch(BASE + "/enrollment-requests/" + secondId)
                .session(adminSession)
                .header("X-CSRF-TOKEN", adminCsrf)
                .contentType("application/json")
                .content("{\"decision\":\"rejected\",\"rejectionReason\":\"Wrong section\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("rejected"));

    Integer enrolledCount =
        jdbc.sql("select count(*) from student_course where user_id = ? and course_id = ?")
            .param(student).param(compilers).query(Integer.class).single();
    assertEquals(0, enrolledCount);

    mvc.perform(
            post(BASE + "/" + compilers + "/enrollment-requests")
                .session(studentSession)
                .header("X-CSRF-TOKEN", studentCsrf)
                .contentType("application/json")
                .content("{}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("pending"));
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
