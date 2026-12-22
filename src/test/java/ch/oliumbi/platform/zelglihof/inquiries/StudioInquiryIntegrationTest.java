package ch.oliumbi.platform.zelglihof.inquiries;

import ch.oliumbi.platform.identity.api.SessionCreateRequest;
import ch.oliumbi.platform.identity.api.SessionService;
import com.jayway.jsonpath.JsonPath;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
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

@SpringBootTest(properties = {
        "ZELGLIHOF_REQUESTS_EMAIL=inbox@zelglihof.test",
        "ZELGLIHOF_NEWSLETTER_EMAIL=newsletter@zelglihof.test",
        "MESSAGING_SENDER_EMAIL=sender@zelglihof.test",
        "ZELGLIHOF_PUBLIC_URL=https://zelglihof.test",
        "messaging.worker.initial-delay-ms=3600000"
})
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class StudioInquiryIntegrationTest {
    private static final String PASSWORD = "Password123";

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("PLATFORM_TEST_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("PLATFORM_TEST_DATABASE_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("PLATFORM_TEST_DATABASE_PASSWORD"));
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
        cleanTables();
    }

    @AfterEach
    void cleanAfter() {
        cleanTables();
    }
    private void cleanTables() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM studio.notification");
        jdbc.update("DELETE FROM queue.message");
        jdbc.update("DELETE FROM studio.account_notification");
        jdbc.update("DELETE FROM identity.account");
        jdbc.update("DELETE FROM zelglihof.inquiry");
        jdbc.update("DELETE FROM zelglihof.product_reservation");
        jdbc.update("DELETE FROM zelglihof.product_variant");
        jdbc.update("DELETE FROM zelglihof.product");
        jdbc.update("DELETE FROM zelglihof.article_image");
        jdbc.update("DELETE FROM zelglihof.article");
        jdbc.update("DELETE FROM zelglihof.promotion");
        jdbc.update("DELETE FROM zelglihof.subscriber");
        jdbc.update("DELETE FROM zelglihof.campaign");
        jdbc.update("DELETE FROM assets.image_variant");
        jdbc.update("DELETE FROM assets.image");
    }

    @Test
    void inquiryListUpdateConflictValidationAndDelete() throws Exception {
        var token = token("manager", "zelglihof.manage");
        var now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        var first = insertInquiry("Anna Muster", "anna@example.test", "hofladen", "new", now.minusMinutes(3));
        var second = insertInquiry("Beat Beispiel", null, "hof", "in-progress", now.minusMinutes(2));
        var third = insertInquiry("Clara Beispiel", "clara@example.test", "other", "new", now.minusMinutes(1));

        mvc.perform(get("/api/v1/studio/zelglihof/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3));
        mvc.perform(get("/api/v1/studio/zelglihof/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(first.toString()));
        mvc.perform(get("/api/v1/studio/zelglihof/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "name,asc")
                        .param("size", "2")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Clara Beispiel"))
                .andExpect(jsonPath("$.page.totalElements").value(3));
        mvc.perform(get("/api/v1/studio/zelglihof/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/studio/zelglihof/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("page", "-1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/studio/zelglihof/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("size", "101"))
                .andExpect(status().isBadRequest());

        var fetched = mvc.perform(get("/api/v1/studio/zelglihof/inquiries/" + first)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value("hofladen"))
                .andExpect(jsonPath("$.phone").value("+41 79 123 45 67"))
                .andExpect(jsonPath("$.submissionId").isNotEmpty())
                .andReturn();
        var firstUpdatedAt = (String) JsonPath.read(fetched.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(get("/api/v1/studio/zelglihof/inquiries/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        mvc.perform(put("/api/v1/studio/zelglihof/inquiries/" + first)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("bogus", firstUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        var updated = mvc.perform(put("/api/v1/studio/zelglihof/inquiries/" + first)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("completed", firstUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("completed"))
                .andReturn();
        var firstUpdatedAt2 = (String) JsonPath.read(updated.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(put("/api/v1/studio/zelglihof/inquiries/" + first)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("in-progress", firstUpdatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        assertThat(firstUpdatedAt2).isNotEqualTo(firstUpdatedAt);
        mvc.perform(put("/api/v1/studio/zelglihof/inquiries/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("completed", firstUpdatedAt2)))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/v1/studio/zelglihof/inquiries/" + second)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/studio/zelglihof/inquiries/" + second)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/studio/zelglihof/inquiries/" + second)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM zelglihof.inquiry", Integer.class)).isEqualTo(2);
        assertThat(third).isNotNull();
    }

    @Test
    void requiresSessionAndZelglihofPermission() throws Exception {
        var outsider = token("outsider", "jublawoma.manage");
        var manager = token("manager", "zelglihof.manage");
        var endpoints = new String[]{"/api/v1/studio/zelglihof/inquiries"};
        for (var endpoint : endpoints) {
            mvc.perform(get(endpoint))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
            mvc.perform(get(endpoint).header(HttpHeaders.AUTHORIZATION, "Bearer wrong-token"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
            mvc.perform(get(endpoint).header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
            mvc.perform(get(endpoint).header(HttpHeaders.AUTHORIZATION, "Bearer " + manager))
                    .andExpect(status().isOk());
        }
    }

    private String token(String name, String... permissions) {
        var accountId = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, accountId, name, name + "@example.test", passwords.encode(PASSWORD), true, now, now);
        for (var permission : permissions) {
            jdbc.update("""
                    INSERT INTO identity.account_permission (account_id, permission, created_at, updated_at)
                    VALUES (?, ?, ?, ?)
                    """, accountId, permission, now, now);
        }
        return sessions.create(new SessionCreateRequest(name, PASSWORD)).token();
    }

    private UUID insertImage(String site, boolean visible, String alt) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO assets.image (id, site, "public", alt, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, site, visible, alt, now, now);
        return id;
    }


    private UUID insertInquiry(String name,
                               String email,
                               String subject,
                               String status,
                               OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO zelglihof.inquiry (
                    id, status, subject, name, phone, email, message, submission_id, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, '+41 79 123 45 67', ?, 'Nachricht mit genug Zeichen.', ?, ?, ?)
                """, id, status, subject, name, email, UUID.randomUUID(), createdAt, createdAt);
        return id;
    }


    private static String inquiryUpdateBody(String status, String updatedAt) {
        return "{\"values\":{\"status\":\"" + status + "\"},\"updatedAt\":" + jsonString(updatedAt) + "}";
    }


    private static String jsonString(Object value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
