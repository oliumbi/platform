package ch.oliumbi.platform.unclet.showcases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.oliumbi.platform.identity.api.SessionService;
import ch.oliumbi.platform.unclet.service.UncletIntegrationSupport;
import com.jayway.jsonpath.JsonPath;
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

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class ShowcaseImageStudioIntegrationTest {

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
        var showcaseId = insertShowcase("image-auth");
        mvc.perform(get("/api/v1/studio/unclet/showcase-images").param("showcaseId", showcaseId.toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
        mvc.perform(get("/api/v1/studio/unclet/showcase-images")
                        .param("showcaseId", showcaseId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer wrong-token"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/studio/unclet/showcase-images")
                        .param("showcaseId", showcaseId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("outsider", "jublawoma.manage")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(get("/api/v1/studio/unclet/showcase-images")
                        .param("showcaseId", showcaseId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("admin", "studio.admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(get("/api/v1/studio/unclet/showcase-images")
                        .param("showcaseId", showcaseId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("manager", "unclet.manage")))
                .andExpect(status().isOk());
    }

    @Test
    void createUpdateConflictAndDeleteShowcaseImage() throws Exception {
        var token = token("manager", "unclet.manage");
        var showcaseId = insertShowcase("gallery-showcase");
        var imageId = UncletIntegrationSupport.insertImage(jdbc, "unclet", true, "Gallery alt");
        var wrongSiteId = UncletIntegrationSupport.insertImage(jdbc, "jublawoma", true, "Wrong site");

        var created = mvc.perform(post("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(imageBody(showcaseId, imageId, "Gallery description")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.showcaseId").value(showcaseId.toString()))
                .andExpect(jsonPath("$.imageId").value(imageId.toString()))
                .andExpect(jsonPath("$.description").value("Gallery description"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andReturn();
        var updatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(post("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(imageBody(showcaseId, imageId, "Duplicate")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(post("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(imageBody(showcaseId, wrongSiteId, "Wrong site")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(get("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("showcaseId", showcaseId.toString())
                        .param("search", "gallery"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].imageId").value(imageId.toString()));
        mvc.perform(get("/api/v1/studio/unclet/showcase-images/" + showcaseId + "/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Gallery description"));
        mvc.perform(put("/api/v1/studio/unclet/showcase-images/" + showcaseId + "/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(imageUpdateBody(showcaseId, UUID.randomUUID(), "Wrong key", updatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(put("/api/v1/studio/unclet/showcase-images/" + showcaseId + "/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(imageUpdateBody(showcaseId, imageId, "Updated gallery", updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Updated gallery"));
        mvc.perform(put("/api/v1/studio/unclet/showcase-images/" + showcaseId + "/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(imageUpdateBody(showcaseId, imageId, "Stale gallery", updatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(delete("/api/v1/studio/unclet/showcase-images/" + showcaseId + "/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/studio/unclet/showcase-images/" + showcaseId + "/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/studio/unclet/showcase-images/" + showcaseId + "/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM studio.audit_event
                WHERE site = 'unclet' AND action = 'showcase-image.create' AND entity_id = ?
                  AND actor_name = 'manager'
                """, Integer.class, showcaseId + "/" + imageId))
                .isEqualTo(1);
    }

    @Test
    void listSearchSortPaginationValidationAndMissingRows() throws Exception {
        var token = token("manager", "unclet.manage");
        var showcaseId = insertShowcase("sorted-showcase");
        var alphaId = UncletIntegrationSupport.insertImage(jdbc, "unclet", true, "Alpha alt");
        var betaId = UncletIntegrationSupport.insertImage(jdbc, "unclet", true, "Beta alt");
        mvc.perform(post("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(imageBody(showcaseId, alphaId, "Alpha")))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(imageBody(showcaseId, betaId, "Beta")))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("showcaseId", showcaseId.toString())
                        .param("sort", "description,asc")
                        .param("size", "1")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].description").value("Beta"))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));
        mvc.perform(get("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("showcaseId", showcaseId.toString())
                        .param("sort", "description,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].description").value("Alpha"))
                .andExpect(jsonPath("$.content[1].description").value("Beta"));
        mvc.perform(get("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("showcaseId", showcaseId.toString())
                        .param("search", "alp"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(get("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("showcaseId", "not-a-uuid"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("showcaseId", showcaseId.toString())
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("showcaseId", showcaseId.toString())
                        .param("search", "x".repeat(241)))
                .andExpect(status().isBadRequest());

        var unknownShowcase = UUID.randomUUID();
        mvc.perform(post("/api/v1/studio/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(imageBody(unknownShowcase, alphaId, "Missing parent")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        var missingImage = UUID.randomUUID();
        mvc.perform(put("/api/v1/studio/unclet/showcase-images/" + showcaseId + "/" + missingImage)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(imageUpdateBody(
                                showcaseId,
                                missingImage,
                                "Missing",
                                OffsetDateTime.now().toString())))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/studio/unclet/showcase-images/" + showcaseId + "/" + missingImage)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    private UUID insertShowcase(String slug) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO unclet.showcase (id, slug, title, location, guest_count, published, created_at, updated_at)
                VALUES (?, ?, ?, 'Zurich', 10, true, ?, ?)
                """, id, slug, slug, now, now);
        return id;
    }

    private String token(String name, String... permissions) {
        return UncletIntegrationSupport.token(jdbc, passwords, sessions, name, permissions);
    }

    private static String imageBody(UUID showcaseId, UUID imageId, String description) {
        return """
                {"showcaseId":"%s","imageId":"%s","description":"%s"}
                """.formatted(showcaseId, imageId, description);
    }

    private static String imageUpdateBody(UUID showcaseId, UUID imageId, String description, String updatedAt) {
        return "{\"values\":" + imageBody(showcaseId, imageId, description) + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }
}
