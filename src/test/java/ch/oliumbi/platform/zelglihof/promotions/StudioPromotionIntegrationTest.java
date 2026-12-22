package ch.oliumbi.platform.zelglihof.promotions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

@SpringBootTest(
        properties = {
            "ZELGLIHOF_REQUESTS_EMAIL=inbox@zelglihof.test",
            "ZELGLIHOF_NEWSLETTER_EMAIL=newsletter@zelglihof.test",
            "MESSAGING_SENDER_EMAIL=sender@zelglihof.test",
            "ZELGLIHOF_PUBLIC_URL=https://zelglihof.test",
            "messaging.worker.initial-delay-ms=3600000"
        })
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class StudioPromotionIntegrationTest {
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
        jdbc.update("DELETE FROM zelglihof.promotion");
        jdbc.update("DELETE FROM zelglihof.product_reservation");
        jdbc.update("DELETE FROM zelglihof.product_variant");
        jdbc.update("DELETE FROM zelglihof.product");
        jdbc.update("DELETE FROM zelglihof.article_image");
        jdbc.update("DELETE FROM zelglihof.article");
        jdbc.update("DELETE FROM zelglihof.inquiry");
        jdbc.update("DELETE FROM zelglihof.subscriber");
        jdbc.update("DELETE FROM zelglihof.campaign");
        jdbc.update("DELETE FROM assets.image_variant");
        jdbc.update("DELETE FROM assets.image");
    }

    @Test
    void promotionCrudValidationConflictPaginationAndPublicVisibility() throws Exception {
        var token = token("manager", "zelglihof.manage");
        var imageId = insertImage("zelglihof", true, "Aktion alt");
        var wrongSiteImageId = insertImage("unclet", true, "Wrong site");
        var now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        var startsAt = now.minusHours(1).toString();
        var endsAt = now.plusHours(1).toString();

        var created = mvc.perform(post("/api/v1/studio/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody(
                                "  Active promotion  ",
                                "Description",
                                "https://example.test",
                                imageId,
                                startsAt,
                                endsAt)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Active promotion"))
                .andExpect(jsonPath("$.imageId").value(imageId.toString()))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andReturn();
        var id = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        var updatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(get("/api/v1/public/zelglihof/promotions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Active promotion"));

        mvc.perform(post("/api/v1/studio/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody(
                                "Later promotion",
                                "Description",
                                "/relative",
                                null,
                                now.plusDays(2).toString(),
                                now.plusDays(3).toString())))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/studio/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id.toString()));

        mvc.perform(get("/api/v1/studio/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "title,asc")
                        .param("size", "1")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Later promotion"))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        mvc.perform(get("/api/v1/studio/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "title,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Active promotion"))
                .andExpect(jsonPath("$.content[1].title").value("Later promotion"));

        mvc.perform(get("/api/v1/studio/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("page", "x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(post("/api/v1/studio/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("", "Description", "https://example.test", null, startsAt, endsAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[0].path").value("title"));
        mvc.perform(post("/api/v1/studio/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody(
                                "Bad link", "Description", "javascript:alert(1)", null, startsAt, endsAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("Bad range", "Description", "/ok", null, endsAt, startsAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                promotionBody("Wrong image", "Description", "/ok", wrongSiteImageId, startsAt, endsAt)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        mvc.perform(put("/api/v1/studio/zelglihof/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionUpdateBody("", "Description", "/ok", null, startsAt, endsAt, updatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields").isArray());

        mvc.perform(put("/api/v1/studio/zelglihof/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionUpdateBody(
                                "Stale",
                                "Description",
                                "/ok",
                                null,
                                startsAt,
                                endsAt,
                                now.minusDays(1).toString())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        var updated = mvc.perform(put("/api/v1/studio/zelglihof/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionUpdateBody(
                                "Updated promotion", "Description", "/ok", null, startsAt, endsAt, updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated promotion"))
                .andReturn();
        assertThat((String) JsonPath.read(updated.getResponse().getContentAsString(), "$.updatedAt"))
                .isNotEqualTo(updatedAt);
        mvc.perform(get("/api/v1/public/zelglihof/promotions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Updated promotion"));

        mvc.perform(delete("/api/v1/studio/zelglihof/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/studio/zelglihof/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/studio/zelglihof/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(get("/api/v1/public/zelglihof/promotions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void requiresSessionAndZelglihofPermission() throws Exception {
        var outsider = token("outsider", "jublawoma.manage");
        var manager = token("manager", "zelglihof.manage");
        var endpoints = new String[] {"/api/v1/studio/zelglihof/promotions"};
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

    private static String promotionBody(
            String title, String description, String link, UUID imageId, String startsAt, String endsAt) {
        return """
                {
                  "title": %s,
                  "description": "%s",
                  "link": "%s",
                  "imageId": %s,
                  "startsAt": "%s",
                  "endsAt": "%s"
                }
                """.formatted(jsonString(title), description, link, jsonString(imageId), startsAt, endsAt);
    }

    private static String promotionUpdateBody(
            String title,
            String description,
            String link,
            UUID imageId,
            String startsAt,
            String endsAt,
            String updatedAt) {
        return "{\"values\":" + promotionBody(title, description, link, imageId, startsAt, endsAt) + ",\"updatedAt\":"
                + jsonString(updatedAt) + "}";
    }

    private static String jsonString(Object value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
