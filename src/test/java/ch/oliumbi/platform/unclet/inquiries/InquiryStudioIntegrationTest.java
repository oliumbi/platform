package ch.oliumbi.platform.unclet.inquiries;

import ch.oliumbi.platform.identity.api.SessionService;
import ch.oliumbi.platform.unclet.service.UncletIntegrationSupport;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class InquiryStudioIntegrationTest {

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        UncletIntegrationSupport.configureDatabase(registry);
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PasswordEncoder passwords;

    @Autowired
    private SessionService sessions;

    private MockMvc mvc;

    @BeforeEach
    void clean() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        UncletIntegrationSupport.clean(jdbc);
    }

    @Test
    void studioEndpointsRequireSessionAndPermission() throws Exception {
        mvc.perform(get("/api/v1/studio/unclet/inquiries"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
        mvc.perform(get("/api/v1/studio/unclet/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer wrong-token"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/studio/unclet/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("outsider", "jublawoma.manage")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(get("/api/v1/studio/unclet/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("manager", "unclet.manage")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(get("/api/v1/studio/unclet/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("admin", "studio.admin")))
                .andExpect(status().isOk());
    }

    @Test
    void getListUpdateConflictValidationAndDelete() throws Exception {
        var token = token("manager", "unclet.manage");
        var submissionId = UUID.randomUUID();
        var futureDate = LocalDate.now().plusDays(10);
        var id = insertInquiry("Event Person", "person@example.test", "new", futureDate, submissionId, OffsetDateTime.now());

        var created = mvc.perform(get("/api/v1/studio/unclet/inquiries/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("new"))
                .andExpect(jsonPath("$.name").value("Event Person"))
                .andExpect(jsonPath("$.email").value("person@example.test"))
                .andExpect(jsonPath("$.phone").value("+41 79 000 00 00"))
                .andExpect(jsonPath("$.eventOn").value(futureDate.toString()))
                .andExpect(jsonPath("$.location").value("Hall"))
                .andExpect(jsonPath("$.guestCount").value(25))
                .andExpect(jsonPath("$.note").value("Please call"))
                .andExpect(jsonPath("$.submissionId").value(submissionId.toString()))
                .andReturn();
        var updatedAt = com.jayway.jsonpath.JsonPath.read(
                created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(get("/api/v1/studio/unclet/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "event"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id.toString()));
        mvc.perform(put("/api/v1/studio/unclet/inquiries/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("in-progress", (String) updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("in-progress"));
        mvc.perform(put("/api/v1/studio/unclet/inquiries/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("completed", (String) updatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(put("/api/v1/studio/unclet/inquiries/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("bogus", OffsetDateTime.now().toString())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        var missing = UUID.randomUUID();
        mvc.perform(get("/api/v1/studio/unclet/inquiries/" + missing)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/studio/unclet/inquiries/" + missing)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("completed", OffsetDateTime.now().toString())))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/v1/studio/unclet/inquiries/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/studio/unclet/inquiries/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/studio/unclet/inquiries/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM studio.audit_event
                WHERE site = 'unclet' AND action = 'inquiry.update' AND entity_id = ?
                  AND summary = 'in-progress' AND actor_name = 'manager'
                """, Integer.class, id.toString())).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM studio.audit_event
                WHERE site = 'unclet' AND action = 'inquiry.delete' AND entity_id = ?
                  AND actor_name = 'manager'
                """, Integer.class, id.toString())).isEqualTo(1);
    }

    @Test
    void listSearchSortPaginationAndValidation() throws Exception {
        var token = token("manager", "unclet.manage");
        var now = OffsetDateTime.now();
        insertInquiry("Event Person", "person@example.test", "new", LocalDate.now().plusDays(5), null, now);
        insertInquiry("Event Planner", "planner@example.test", "completed", null, null, now.plusSeconds(1));

        mvc.perform(get("/api/v1/studio/unclet/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "plan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Event Planner"));
        mvc.perform(get("/api/v1/studio/unclet/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "name,asc")
                        .param("size", "1")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Event Planner"))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));
        mvc.perform(get("/api/v1/studio/unclet/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "status,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("completed"));
        mvc.perform(get("/api/v1/studio/unclet/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/studio/unclet/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("page", "-1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/studio/unclet/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "x".repeat(241)))
                .andExpect(status().isBadRequest());
    }

    private UUID insertInquiry(String name,
                               String email,
                               String status,
                               LocalDate eventOn,
                               UUID submissionId,
                               OffsetDateTime now) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO unclet.inquiry (
                    id, status, name, email, phone, event_on, location, guest_count, note,
                    submission_id, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, '+41 79 000 00 00', ?, 'Hall', 25, 'Please call', ?, ?, ?)
                """, id, status, name, email, eventOn, submissionId, now, now);
        return id;
    }

    private String token(String name, String... permissions) {
        return UncletIntegrationSupport.token(jdbc, passwords, sessions, name, permissions);
    }

    private static String inquiryUpdateBody(String status, String updatedAt) {
        return "{\"values\":{\"status\":\"" + status + "\"},\"updatedAt\":\"" + updatedAt + "\"}";
    }
}
