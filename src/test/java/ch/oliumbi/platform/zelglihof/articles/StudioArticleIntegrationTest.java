package ch.oliumbi.platform.zelglihof.articles;

import ch.oliumbi.platform.identity.api.SessionCreateRequest;
import ch.oliumbi.platform.identity.api.SessionService;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.OffsetDateTime;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class StudioArticleIntegrationTest {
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
        jdbc.update("DELETE FROM zelglihof.article_image");
        jdbc.update("DELETE FROM zelglihof.article");
        jdbc.update("DELETE FROM zelglihof.product_reservation");
        jdbc.update("DELETE FROM zelglihof.product_variant");
        jdbc.update("DELETE FROM zelglihof.product");
        jdbc.update("DELETE FROM zelglihof.promotion");
        jdbc.update("DELETE FROM zelglihof.inquiry");
        jdbc.update("DELETE FROM zelglihof.subscriber");
        jdbc.update("DELETE FROM zelglihof.campaign");
        jdbc.update("DELETE FROM assets.image_variant");
        jdbc.update("DELETE FROM assets.image");
    }

    @Test
    void articleAndGalleryCrudPublicationConflictAndPublicVisibility() throws Exception {
        var token = token("manager", "zelglihof.manage");
        var coverId = insertImage("zelglihof", true, "Cover alt");
        var galleryId = insertImage("zelglihof", true, "Gallery alt");
        var wrongSiteImageId = insertImage("jublawoma", true, "Wrong site");
        var today = LocalDate.now().toString();

        var created = mvc.perform(post("/api/v1/studio/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("my-article", "My Article", "Description", coverId, "Body",
                                true, today)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("my-article"))
                .andExpect(jsonPath("$.published").value(true))
                .andReturn();
        var articleId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        var updatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(get("/api/v1/public/zelglihof/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].slug").value("my-article"));
        mvc.perform(get("/api/v1/public/zelglihof/latest/my-article"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("My Article"));

        mvc.perform(post("/api/v1/studio/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("my-article", "Duplicate", "Description", null, "Body",
                                false, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(post("/api/v1/studio/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("missing-date", "Title", "Description", null, "Body",
                                true, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("Bad Slug", "Title", "Description", null, "Body",
                                false, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("wrong-image", "Title", "Description", wrongSiteImageId, "Body",
                                false, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        mvc.perform(post("/api/v1/studio/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("draft-article", "Draft", "Description", null, "Body",
                                false, null)))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/public/zelglihof/latest/draft-article"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/studio/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("future-article", "Future", "Description", null, "Body",
                                true, LocalDate.now().plusDays(1).toString())))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/public/zelglihof/latest/future-article"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/public/zelglihof/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));

        var imageCreated = mvc.perform(post("/api/v1/studio/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageBody(articleId, galleryId, "Gallery description")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Gallery description"))
                .andReturn();
        var imageUpdatedAt = (String) JsonPath.read(imageCreated.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(post("/api/v1/studio/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageBody(articleId, galleryId, "Duplicate")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(post("/api/v1/studio/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageBody(articleId, wrongSiteImageId, "Wrong site")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(post("/api/v1/studio/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageBody(UUID.randomUUID(), galleryId, "Missing article")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        mvc.perform(get("/api/v1/studio/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("articleId", articleId.toString())
                        .param("search", "gallery"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].imageId").value(galleryId.toString()));
        mvc.perform(get("/api/v1/studio/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("articleId", articleId.toString())
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(put("/api/v1/studio/zelglihof/article-images/" + articleId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageUpdateBody(articleId, coverId, "Wrong key", imageUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(put("/api/v1/studio/zelglihof/article-images/" + articleId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageUpdateBody(articleId, galleryId, "Updated description", imageUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Updated description"));
        mvc.perform(get("/api/v1/public/zelglihof/latest/my-article"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gallery[0].id").value(galleryId.toString()))
                .andExpect(jsonPath("$.gallery[0].description").value("Updated description"));

        mvc.perform(put("/api/v1/studio/zelglihof/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleUpdateBody("my-article", "Stale", "Description", coverId, "Body",
                                true, today, OffsetDateTime.now().minusDays(1).toString())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        var updated = mvc.perform(put("/api/v1/studio/zelglihof/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleUpdateBody("my-article", "Unpublished", "Description", coverId, "Body",
                                false, today, updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(false))
                .andReturn();
        assertThat((String) JsonPath.read(updated.getResponse().getContentAsString(), "$.updatedAt"))
                .isNotEqualTo(updatedAt);
        mvc.perform(get("/api/v1/public/zelglihof/latest/my-article"))
                .andExpect(status().isNotFound());

        mvc.perform(put("/api/v1/studio/zelglihof/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleUpdateBody("my-article", "Stale", "Description", coverId, "Body",
                                false, today, updatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        mvc.perform(get("/api/v1/studio/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "future"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(get("/api/v1/studio/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "title,asc")
                        .param("size", "2")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        mvc.perform(delete("/api/v1/studio/zelglihof/article-images/" + articleId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/studio/zelglihof/article-images/" + articleId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/studio/zelglihof/article-images/" + articleId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/v1/studio/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageBody(articleId, galleryId, "Cascade check")))
                .andExpect(status().isCreated());
        mvc.perform(delete("/api/v1/studio/zelglihof/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM zelglihof.article_image WHERE article_id = ?", Integer.class, articleId))
                .isZero();
        mvc.perform(get("/api/v1/studio/zelglihof/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/studio/zelglihof/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
    }

    @Test
    void requiresSessionAndZelglihofPermission() throws Exception {
        var outsider = token("outsider", "jublawoma.manage");
        var manager = token("manager", "zelglihof.manage");
        var endpoints = new String[]{"/api/v1/studio/zelglihof/articles", "/api/v1/studio/zelglihof/article-images"};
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
        }
        mvc.perform(get("/api/v1/studio/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + manager))
                .andExpect(status().isOk());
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


    private static String articleBody(String slug,
                                      String title,
                                      String description,
                                      UUID imageId,
                                      String body,
                                      boolean published,
                                      String publishedOn) {
        return """
                {
                  "slug": "%s",
                  "title": "%s",
                  "description": "%s",
                  "imageId": %s,
                  "body": "%s",
                  "published": %s,
                  "publishedOn": %s
                }
                """.formatted(slug, title, description, jsonString(imageId), body, published,
                jsonString(publishedOn));
    }

    private static String articleUpdateBody(String slug,
                                            String title,
                                            String description,
                                            UUID imageId,
                                            String body,
                                            boolean published,
                                            String publishedOn,
                                            String updatedAt) {
        return "{\"values\":" + articleBody(slug, title, description, imageId, body, published, publishedOn)
                + ",\"updatedAt\":" + jsonString(updatedAt) + "}";
    }

    private static String articleImageBody(UUID articleId, UUID imageId, String description) {
        return """
                {"articleId":"%s","imageId":"%s","description":"%s"}
                """.formatted(articleId, imageId, description);
    }

    private static String articleImageUpdateBody(UUID articleId, UUID imageId, String description, String updatedAt) {
        return "{\"values\":" + articleImageBody(articleId, imageId, description)
                + ",\"updatedAt\":" + jsonString(updatedAt) + "}";
    }


    private static String jsonString(Object value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
