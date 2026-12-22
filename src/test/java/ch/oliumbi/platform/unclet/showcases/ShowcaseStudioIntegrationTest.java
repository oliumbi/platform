package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.identity.api.SessionService;
import ch.oliumbi.platform.unclet.service.UncletIntegrationSupport;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class ShowcaseStudioIntegrationTest {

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
    void studioEndpointsRequireSessionAndSitePermission() throws Exception {
        mvc.perform(get("/api/v1/studio/unclet/showcases"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
        mvc.perform(get("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer wrong-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
        var otherSite = token("jublawoma-manager", "jublawoma.manage");
        mvc.perform(get("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherSite))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(post("/api/v1/studio/unclet/showcases")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("blocked", "Blocked", "Zurich", 12, null, false, null, null)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("admin", "studio.admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(get("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("manager", "unclet.manage")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM unclet.showcase", Integer.class)).isZero();
    }

    @Test
    void createShowcaseValidatesInputConflictImageSiteAndAudit() throws Exception {
        var token = token("manager", "unclet.manage");
        var coverId = UncletIntegrationSupport.insertImage(jdbc, "unclet", true, "Cover alt");
        var wrongSiteId = UncletIntegrationSupport.insertImage(jdbc, "jublawoma", true, "Wrong site");
        var today = LocalDate.now().toString();

        var created = mvc.perform(post("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("my-showcase", "  My Showcase  ", "Zurich", 12, coverId,
                                true, today, "Body")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("my-showcase"))
                .andExpect(jsonPath("$.title").value("My Showcase"))
                .andExpect(jsonPath("$.location").value("Zurich"))
                .andExpect(jsonPath("$.guestCount").value(12))
                .andExpect(jsonPath("$.imageId").value(coverId.toString()))
                .andExpect(jsonPath("$.published").value(true))
                .andExpect(jsonPath("$.publishedOn").value(today))
                .andExpect(jsonPath("$.body").value("Body"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andReturn();
        var id = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));

        mvc.perform(post("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("my-showcase", "Duplicate", "Zurich", 12, null, false, null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(post("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("missing-date", "Title", "Zurich", 12, null, true, null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("Bad Slug", "Title", "Zurich", -1, null, false, null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("invalid-uuid", "Title", "Zurich", 12, null, false, null, null)
                                .replace("\"imageId\": null", "\"imageId\": \"not-a-uuid\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("wrong-image", "Title", "Zurich", 12, wrongSiteId,
                                false, null, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM studio.audit_event
                WHERE site = 'unclet' AND action = 'showcase.create' AND entity_id = ? AND actor_name = 'manager'
                """, Integer.class, id.toString())).isEqualTo(1);
    }

    @Test
    void listSearchSortPaginationAndPublicVisibility() throws Exception {
        var token = token("manager", "unclet.manage");
        var today = LocalDate.now().toString();
        var first = mvc.perform(post("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("alpha-showcase", "Alpha Showcase", "Zurich", 12, null,
                                true, today, "Alpha body")))
                .andExpect(status().isCreated())
                .andReturn();
        var firstId = JsonPath.read(first.getResponse().getContentAsString(), "$.id");
        var second = mvc.perform(post("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("beta-showcase", "100% Beta Showcase", "Bern", 8, null,
                                true, today, "Beta body")))
                .andExpect(status().isCreated())
                .andReturn();
        var secondId = JsonPath.read(second.getResponse().getContentAsString(), "$.id");

        mvc.perform(get("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(2));
        mvc.perform(get("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "BETA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(secondId));
        mvc.perform(get("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "100%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(secondId));
        mvc.perform(get("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "title,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(secondId))
                .andExpect(jsonPath("$.content[1].id").value(firstId));
        mvc.perform(get("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "title,asc")
                        .param("page", "1")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(firstId))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        mvc.perform(get("/api/v1/public/unclet/showcases"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2));
        mvc.perform(get("/api/v1/public/unclet/showcases/alpha-showcase"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Alpha Showcase"));
    }

    @Test
    void updateRejectsStaleConflictDuplicateSlugValidationAndNotFound() throws Exception {
        var token = token("manager", "unclet.manage");
        var coverId = UncletIntegrationSupport.insertImage(jdbc, "unclet", true, "Cover alt");
        var today = LocalDate.now().toString();
        var created = mvc.perform(post("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("my-showcase", "My Showcase", "Zurich", 12, coverId,
                                true, today, "Body")))
                .andExpect(status().isCreated())
                .andReturn();
        var id = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        var updatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(put("/api/v1/studio/unclet/showcases/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseUpdateBody("my-showcase", "Unpublished", "Zurich", 12, coverId,
                                false, today, "Body", updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(false))
                .andExpect(jsonPath("$.title").value("Unpublished"));
        mvc.perform(get("/api/v1/studio/unclet/showcases/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Unpublished"));
        mvc.perform(get("/api/v1/public/unclet/showcases/my-showcase"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/studio/unclet/showcases/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseUpdateBody("my-showcase", "Stale", "Zurich", 12, coverId,
                                false, today, "Body", updatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        var other = mvc.perform(post("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("other-showcase", "Other", "Bern", 4, null,
                                false, null, null)))
                .andExpect(status().isCreated())
                .andReturn();
        var otherId = UUID.fromString(JsonPath.read(other.getResponse().getContentAsString(), "$.id"));
        var otherUpdatedAt = (String) JsonPath.read(other.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(put("/api/v1/studio/unclet/showcases/" + otherId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseUpdateBody("my-showcase", "Collision", "Bern", 4, null,
                                false, null, null, otherUpdatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(put("/api/v1/studio/unclet/showcases/" + otherId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseUpdateBody("other-showcase", "Other", "Bern", 4, null,
                                false, null, null, "not-a-timestamp")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        var missingId = UUID.randomUUID();
        mvc.perform(put("/api/v1/studio/unclet/showcases/" + missingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseUpdateBody("missing-showcase", "Missing", "Bern", 4, null,
                                false, null, null, updatedAt)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(get("/api/v1/studio/unclet/showcases/" + missingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM studio.audit_event
                WHERE site = 'unclet' AND action = 'showcase.update' AND entity_id = ? AND actor_name = 'manager'
                """, Integer.class, id.toString())).isEqualTo(1);
    }

    @Test
    void deleteCascadesGalleryAndRejectsMissingRows() throws Exception {
        var token = token("manager", "unclet.manage");
        var coverId = UncletIntegrationSupport.insertImage(jdbc, "unclet", true, "Cover alt");
        var galleryId = UncletIntegrationSupport.insertImage(jdbc, "unclet", true, "Gallery alt");
        var created = mvc.perform(post("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("delete-showcase", "Delete", "Zurich", 10, coverId,
                                true, LocalDate.now().toString(), "Body")))
                .andExpect(status().isCreated())
                .andReturn();
        var id = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        mvc.perform(post("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"showcaseId":"%s","imageId":"%s","description":"Gallery"}
                                """.formatted(id, galleryId)))
                .andExpect(status().isCreated());

        mvc.perform(delete("/api/v1/studio/unclet/showcases/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM unclet.showcase_image WHERE showcase_id = ?", Integer.class, id)).isZero();
        mvc.perform(get("/api/v1/studio/unclet/showcases/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/studio/unclet/showcases/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        var missingId = UUID.randomUUID();
        mvc.perform(delete("/api/v1/studio/unclet/showcases/" + missingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("page", "-1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "x".repeat(241)))
                .andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM studio.audit_event
                WHERE site = 'unclet' AND action = 'showcase.delete' AND entity_id = ? AND actor_name = 'manager'
                """, Integer.class, id.toString())).isEqualTo(1);
    }

    private String token(String name, String... permissions) {
        return UncletIntegrationSupport.token(jdbc, passwords, sessions, name, permissions);
    }

    private static String showcaseBody(String slug,
                                       String title,
                                       String location,
                                       int guestCount,
                                       UUID imageId,
                                       boolean published,
                                       String publishedOn,
                                       String body) {
        return """
                {
                  "slug": "%s",
                  "title": "%s",
                  "location": "%s",
                  "guestCount": %s,
                  "imageId": %s,
                  "published": %s,
                  "publishedOn": %s,
                  "body": %s
                }
                """.formatted(slug, title, location, guestCount, jsonString(imageId), published,
                jsonString(publishedOn), jsonString(body));
    }

    private static String showcaseUpdateBody(String slug,
                                             String title,
                                             String location,
                                             int guestCount,
                                             UUID imageId,
                                             boolean published,
                                             String publishedOn,
                                             String body,
                                             String updatedAt) {
        return "{\"values\":"
                + showcaseBody(slug, title, location, guestCount, imageId, published, publishedOn, body)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String jsonString(Object value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
