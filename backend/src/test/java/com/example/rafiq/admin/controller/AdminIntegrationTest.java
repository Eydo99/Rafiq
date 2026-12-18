package com.example.rafiq.admin.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.session.BrowserLoginSession;
import com.jayway.jsonpath.JsonPath;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminIntegrationTest {
  private static final String ADMIN = "/api/v1/admin";

  @Autowired private MockMvc mvc;
  @Autowired private JdbcClient jdbc;
  @Autowired private PasswordEncoder passwords;
  @Autowired private BrowserLoginSession browserLoginSession;

  @Test
  void enforcesAuthAndAdminRoleAcrossEndpoints() throws Exception {
    mvc.perform(get(ADMIN + "/overview")).andExpect(status().isUnauthorized());

    createUser("admin-int-student", "STUDENT", false);
    MockHttpSession studentSession = login("admin-int-student");

    mvc.perform(get(ADMIN + "/overview").session(studentSession))
        .andExpect(status().isForbidden());
    mvc.perform(get(ADMIN + "/users").session(studentSession)).andExpect(status().isForbidden());
  }

  @Test
  void managesUsersClassesLeadersResourcesAndAuditLog() throws Exception {
    UUID adminId = createUser("admin-int-root", "ADMIN", true);
    jdbc.sql("insert into app_user_role (user_id, role_code) values (:id, 'STUDENT')")
        .param("id", adminId)
        .update();
    UUID studentId = createUser("admin-int-member", "STUDENT", false);

    MockHttpSession adminSession = establishAdminSession(adminId, "admin-int-root");
    String csrf = csrf(adminSession);

    mvc.perform(get(ADMIN + "/overview").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.metrics.totalUsers").isNumber());

    // Unfiltered list endpoints must work without nullable filter parameters.
    mvc.perform(get(ADMIN + "/users").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items").isArray());
    mvc.perform(get(ADMIN + "/classes").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items").isArray());
    mvc.perform(get(ADMIN + "/enrollment-requests").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items").isArray());
    mvc.perform(get(ADMIN + "/resources").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items").isArray());

    // Promote student to ADMIN + STUDENT
    mvc.perform(
            put(ADMIN + "/users/" + studentId + "/roles")
                .session(adminSession)
                .header("X-CSRF-TOKEN", csrf)
                .contentType("application/json")
                .content("{\"roleCodes\":[\"STUDENT\",\"ADMIN\"],\"reason\":\"Co-admin\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.roleCodes", hasItem("ADMIN")))
        .andExpect(jsonPath("$.roleCodes", hasItem("STUDENT")));

    // Create class
    var createClassRes =
        mvc.perform(
                post(ADMIN + "/classes")
                    .session(adminSession)
                    .header("X-CSRF-TOKEN", csrf)
                    .contentType("application/json")
                    .content(
                        """
                        {
                          "name": "Compiler Design",
                          "code": "CSE410",
                          "lecturerName": "Dr. Hany",
                          "semester": "Spring",
                          "academicYear": "2026/2027",
                          "status": "active"
                        }
                        """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").value("CSE410"))
            .andReturn();

    String courseId = JsonPath.read(createClassRes.getResponse().getContentAsString(), "$.id");

    mvc.perform(
            get(ADMIN + "/classes")
                .param("semester", "Spring")
                .session(adminSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[?(@.code == 'CSE410')].semester", hasItem("Spring")));

    // Assign class leader
    mvc.perform(
            put(ADMIN + "/classes/" + courseId + "/leader")
                .session(adminSession)
                .header("X-CSRF-TOKEN", csrf)
                .contentType("application/json")
                .content(
                    """
                    {
                      "userId": "%s",
                      "classRole": "LEADER",
                      "reason": "Class rep"
                    }
                    """
                        .formatted(studentId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.leaders[0].role").value("LEADER"));

    // Create a resource and toggle release
    UUID resourceId = UUID.randomUUID();
    jdbc.sql(
            """
            insert into resource (id, course_id, kind, title, resource_url, is_released)
            values (:id, :courseId, 'sheet', 'Sheet 1', 'https://drive.google.com/file/d/1/view', true)
            """)
        .param("id", resourceId)
        .param("courseId", UUID.fromString(courseId))
        .update();

    mvc.perform(
            patch(ADMIN + "/resources/" + resourceId + "/release")
                .session(adminSession)
                .header("X-CSRF-TOKEN", csrf)
                .contentType("application/json")
                .content("{\"released\":false,\"reason\":\"Draft check\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.released").value(false));

    // Audit log captured all actions
    var auditRes =
        mvc.perform(get(ADMIN + "/audit-logs").session(adminSession))
            .andExpect(status().isOk())
            .andExpect(
                jsonPath(
                    "$.items[*].action",
                    hasItems(
                        "UPDATE_USER_ROLES",
                        "CREATE_CLASS",
                        "ASSIGN_CLASS_ROLE",
                        "SET_RESOURCE_RELEASE")))
            .andReturn();
    Integer logCount =
        JsonPath.read(auditRes.getResponse().getContentAsString(), "$.items.length()");
    assertEquals(4, logCount);

    // Prevent self-demotion
    mvc.perform(
            put(ADMIN + "/users/" + adminId + "/roles")
                .session(adminSession)
                .header("X-CSRF-TOKEN", csrf)
                .contentType("application/json")
                .content("{\"roleCodes\":[\"STUDENT\"]}"))
        .andExpect(status().isConflict());

    // Delete cache on uncached resource returns 404
    mvc.perform(
            delete(ADMIN + "/resources/" + resourceId + "/cache")
                .session(adminSession)
                .header("X-CSRF-TOKEN", csrf))
        .andExpect(status().isNotFound());
  }

  private UUID createUser(String username, String role, boolean withTotp) {
    UUID id = UUID.randomUUID();
    String email = username + "@example.test";
    jdbc.sql(
            """
            insert into app_user (id, original_email, canonical_email, username)
            values (:id, :email, :email, :username)
            """)
        .param("id", id)
        .param("email", email)
        .param("username", username)
        .update();
    jdbc.sql(
            """
            insert into password_credential (user_id, password_hash)
            values (:id, :hash)
            """)
        .param("id", id)
        .param("hash", passwords.encode("Password123!"))
        .update();
    jdbc.sql("insert into app_user_role (user_id, role_code) values (:id, :role)")
        .param("id", id)
        .param("role", role)
        .update();
    if (withTotp) {
      jdbc.sql(
              """
              insert into user_totp_factor (user_id, secret_ciphertext, status, activated_at)
              values (:id, :secret, 'ACTIVE', current_timestamp)
              """)
          .param("id", id)
          .param("secret", new byte[] {1, 2, 3})
          .update();
    }
    return id;
  }

  private MockHttpSession establishAdminSession(UUID userId, String username) {
    MockHttpSession session = new MockHttpSession();
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(session);
    MockHttpServletResponse response = new MockHttpServletResponse();
    browserLoginSession.establish(
        new AuthenticatedAccount(userId, username, Set.of("ADMIN", "STUDENT")),
        request,
        response);
    SecurityContextHolder.clearContext();
    return (MockHttpSession) request.getSession(false);
  }

  private MockHttpSession login(String username) throws Exception {
    var csrfResult = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
    MockHttpSession session = (MockHttpSession) csrfResult.getRequest().getSession(false);
    String token = JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.token");
    mvc.perform(
            post("/api/auth/login")
                .session(session)
                .header("X-CSRF-TOKEN", token)
                .contentType("application/json")
                .content(
                    """
                    {
                      "email": "%s@example.test",
                      "password": "Password123!"
                    }
                    """
                        .formatted(username)))
        .andExpect(status().is2xxSuccessful());
    return session;
  }

  private String csrf(MockHttpSession session) throws Exception {
    var result =
        mvc.perform(get("/api/auth/csrf").session(session)).andExpect(status().isOk()).andReturn();
    return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
  }
}
