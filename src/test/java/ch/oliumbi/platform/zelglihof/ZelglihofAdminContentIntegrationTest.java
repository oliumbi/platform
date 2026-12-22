package ch.oliumbi.platform.zelglihof;

import ch.oliumbi.platform.identity.api.SessionCreateRequest;
import ch.oliumbi.platform.identity.api.SessionService;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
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
class ZelglihofAdminContentIntegrationTest {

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
        jdbc.update("DELETE FROM jublawoma.donation_commitment");
        jdbc.update("DELETE FROM jublawoma.donation_item");
        jdbc.update("DELETE FROM jublawoma.donation");
        jdbc.update("DELETE FROM jublawoma.story_image");
        jdbc.update("DELETE FROM jublawoma.story");
        jdbc.update("DELETE FROM jublawoma.promotion");
        jdbc.update("DELETE FROM jublawoma.event");
        jdbc.update("DELETE FROM jublawoma.member");
        jdbc.update("DELETE FROM unclet.showcase_image");
        jdbc.update("DELETE FROM unclet.showcase");
        jdbc.update("DELETE FROM unclet.review");
        jdbc.update("DELETE FROM unclet.inquiry");
        jdbc.update("DELETE FROM zelglihof.product_reservation");
        jdbc.update("DELETE FROM zelglihof.product_variant");
        jdbc.update("DELETE FROM zelglihof.product");
        jdbc.update("DELETE FROM zelglihof.article_image");
        jdbc.update("DELETE FROM zelglihof.article");
        jdbc.update("DELETE FROM zelglihof.promotion");
        jdbc.update("DELETE FROM zelglihof.inquiry");
        jdbc.update("DELETE FROM zelglihof.subscriber");
        jdbc.update("DELETE FROM zelglihof.campaign");
        jdbc.update("DELETE FROM assets.image_variant");
        jdbc.update("DELETE FROM assets.image");
    }

    @Test
    void adminEndpointsRequireSessionAndZelglihofPermission() throws Exception {
        var outsider = token("outsider", "jublawoma.manage");
        var manager = token("manager", "zelglihof.manage");
        var admin = token("admin", "studio.admin");

        var endpoints = new String[]{
                "/api/v1/admin/zelglihof/promotions",
                "/api/v1/admin/zelglihof/articles",
                "/api/v1/admin/zelglihof/article-images",
                "/api/v1/admin/zelglihof/products",
                "/api/v1/admin/zelglihof/product-variants",
                "/api/v1/admin/zelglihof/product-reservations",
                "/api/v1/admin/zelglihof/inquiries"
        };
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

        mvc.perform(get("/api/v1/admin/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(get("/api/v1/admin/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(get("/api/v1/admin/zelglihof/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void promotionCrudValidationConflictPaginationAndPublicVisibility() throws Exception {
        var token = token("manager", "zelglihof.manage");
        var imageId = insertImage("zelglihof", true, "Aktion alt");
        var wrongSiteImageId = insertImage("unclet", true, "Wrong site");
        var now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        var startsAt = now.minusHours(1).toString();
        var endsAt = now.plusHours(1).toString();

        var created = mvc.perform(post("/api/v1/admin/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("  Active promotion  ", "Description", "https://example.test",
                                imageId, startsAt, endsAt)))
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

        mvc.perform(post("/api/v1/admin/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("Later promotion", "Description", "/relative", null,
                                now.plusDays(2).toString(), now.plusDays(3).toString())))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/admin/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id.toString()));

        mvc.perform(get("/api/v1/admin/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "title,asc")
                        .param("size", "1")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Later promotion"))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        mvc.perform(get("/api/v1/admin/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "title,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Active promotion"))
                .andExpect(jsonPath("$.content[1].title").value("Later promotion"));

        mvc.perform(get("/api/v1/admin/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/admin/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("page", "x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/admin/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(post("/api/v1/admin/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("", "Description", "https://example.test", null, startsAt, endsAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[0].path").value("title"));
        mvc.perform(post("/api/v1/admin/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("Bad link", "Description", "javascript:alert(1)", null, startsAt, endsAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("Bad range", "Description", "/ok", null, endsAt, startsAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/zelglihof/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("Wrong image", "Description", "/ok", wrongSiteImageId, startsAt, endsAt)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        mvc.perform(put("/api/v1/admin/zelglihof/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionUpdateBody("", "Description", "/ok", null, startsAt, endsAt, updatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields").isArray());

        mvc.perform(put("/api/v1/admin/zelglihof/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionUpdateBody("Stale", "Description", "/ok", null, startsAt, endsAt,
                                now.minusDays(1).toString())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        var updated = mvc.perform(put("/api/v1/admin/zelglihof/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionUpdateBody("Updated promotion", "Description", "/ok", null, startsAt, endsAt, updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated promotion"))
                .andReturn();
        assertThat((String) JsonPath.read(updated.getResponse().getContentAsString(), "$.updatedAt"))
                .isNotEqualTo(updatedAt);
        mvc.perform(get("/api/v1/public/zelglihof/promotions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Updated promotion"));

        mvc.perform(delete("/api/v1/admin/zelglihof/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/admin/zelglihof/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/admin/zelglihof/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(get("/api/v1/public/zelglihof/promotions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void articleAndGalleryCrudPublicationConflictAndPublicVisibility() throws Exception {
        var token = token("manager", "zelglihof.manage");
        var coverId = insertImage("zelglihof", true, "Cover alt");
        var galleryId = insertImage("zelglihof", true, "Gallery alt");
        var wrongSiteImageId = insertImage("jublawoma", true, "Wrong site");
        var today = LocalDate.now().toString();

        var created = mvc.perform(post("/api/v1/admin/zelglihof/articles")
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

        mvc.perform(post("/api/v1/admin/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("my-article", "Duplicate", "Description", null, "Body",
                                false, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(post("/api/v1/admin/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("missing-date", "Title", "Description", null, "Body",
                                true, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("Bad Slug", "Title", "Description", null, "Body",
                                false, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("wrong-image", "Title", "Description", wrongSiteImageId, "Body",
                                false, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        mvc.perform(post("/api/v1/admin/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("draft-article", "Draft", "Description", null, "Body",
                                false, null)))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/public/zelglihof/latest/draft-article"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/admin/zelglihof/articles")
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

        var imageCreated = mvc.perform(post("/api/v1/admin/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageBody(articleId, galleryId, "Gallery description")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Gallery description"))
                .andReturn();
        var imageUpdatedAt = (String) JsonPath.read(imageCreated.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(post("/api/v1/admin/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageBody(articleId, galleryId, "Duplicate")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(post("/api/v1/admin/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageBody(articleId, wrongSiteImageId, "Wrong site")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(post("/api/v1/admin/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageBody(UUID.randomUUID(), galleryId, "Missing article")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        mvc.perform(get("/api/v1/admin/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/admin/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("articleId", articleId.toString())
                        .param("search", "gallery"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].imageId").value(galleryId.toString()));
        mvc.perform(get("/api/v1/admin/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("articleId", articleId.toString())
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(put("/api/v1/admin/zelglihof/article-images/" + articleId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageUpdateBody(articleId, coverId, "Wrong key", imageUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(put("/api/v1/admin/zelglihof/article-images/" + articleId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageUpdateBody(articleId, galleryId, "Updated description", imageUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Updated description"));
        mvc.perform(get("/api/v1/public/zelglihof/latest/my-article"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gallery[0].id").value(galleryId.toString()))
                .andExpect(jsonPath("$.gallery[0].description").value("Updated description"));

        mvc.perform(put("/api/v1/admin/zelglihof/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleUpdateBody("my-article", "Stale", "Description", coverId, "Body",
                                true, today, OffsetDateTime.now().minusDays(1).toString())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        var updated = mvc.perform(put("/api/v1/admin/zelglihof/articles/" + articleId)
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

        mvc.perform(put("/api/v1/admin/zelglihof/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleUpdateBody("my-article", "Stale", "Description", coverId, "Body",
                                false, today, updatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        mvc.perform(get("/api/v1/admin/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "future"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(get("/api/v1/admin/zelglihof/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "title,asc")
                        .param("size", "2")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        mvc.perform(delete("/api/v1/admin/zelglihof/article-images/" + articleId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/admin/zelglihof/article-images/" + articleId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/admin/zelglihof/article-images/" + articleId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/v1/admin/zelglihof/article-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleImageBody(articleId, galleryId, "Cascade check")))
                .andExpect(status().isCreated());
        mvc.perform(delete("/api/v1/admin/zelglihof/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM zelglihof.article_image WHERE article_id = ?", Integer.class, articleId))
                .isZero();
        mvc.perform(get("/api/v1/admin/zelglihof/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/admin/zelglihof/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
    }

    @Test
    void productAndVariantCrudArchiveDeleteRulesImagesAndPublicVisibility() throws Exception {
        var token = token("manager", "zelglihof.manage");
        var imageId = insertImage("zelglihof", true, "Hofkiste alt");
        var wrongSiteImageId = insertImage("unclet", true, "Wrong site");
        var now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);

        mvc.perform(post("/api/v1/admin/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("Bad window", "Description", "Body", null, true, true,
                                now.plusDays(2).toString(), now.plusDays(1).toString())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("Equal window", "Description", "Body", null, true, true,
                                now.toString(), now.toString())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("Wrong image", "Description", "Body", wrongSiteImageId, true, true,
                                null, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        var created = mvc.perform(post("/api/v1/admin/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("  Hofkiste  ", "Description", "Body", imageId, true, true,
                                null, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Hofkiste"))
                .andExpect(jsonPath("$.imageId").value(imageId.toString()))
                .andExpect(jsonPath("$.archivedAt").doesNotExist())
                .andExpect(jsonPath("$.archivedBy").doesNotExist())
                .andReturn();
        var productId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        var productUpdatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        var offSeasonCreated = mvc.perform(post("/api/v1/admin/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("Saisonkiste", "Description", "Body", null, true, true,
                                now.plusDays(1).toString(), now.plusDays(3).toString())))
                .andExpect(status().isCreated())
                .andReturn();
        var offSeasonId = UUID.fromString(JsonPath.read(offSeasonCreated.getResponse().getContentAsString(), "$.id"));
        mvc.perform(post("/api/v1/admin/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("Versteckt", "Description", "Body", null, false, false,
                                null, null)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/public/zelglihof/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2));

        mvc.perform(put("/api/v1/admin/zelglihof/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productUpdateBody("Stale", "Description", "Body", null, true, true,
                                null, null, now.minusDays(1).toString())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(put("/api/v1/admin/zelglihof/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productUpdateBody("", "Description", "Body", null, true, true,
                                null, null, productUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        var updatedProduct = mvc.perform(put("/api/v1/admin/zelglihof/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productUpdateBody("Hofkiste Neu", "Description", "Body", null, true, true,
                                null, null, productUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Hofkiste Neu"))
                .andReturn();
        var productUpdatedAt2 = (String) JsonPath.read(updatedProduct.getResponse().getContentAsString(), "$.updatedAt");
        assertThat(productUpdatedAt2).isNotEqualTo(productUpdatedAt);
        mvc.perform(get("/api/v1/public/zelglihof/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.name == 'Hofkiste Neu')]").isNotEmpty());

        mvc.perform(get("/api/v1/admin/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantBody(productId, "Wrong image", null, wrongSiteImageId, "CHF 1.00", 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(post("/api/v1/admin/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantBody(productId, "Negative", null, null, "CHF 1.00", -1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantBody(UUID.randomUUID(), "Missing product", null, null, "CHF 1.00", 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        var variantCreated = mvc.perform(post("/api/v1/admin/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantBody(productId, "Klein", "Kleine Kiste", imageId, "CHF 20.00", 5)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Klein"))
                .andExpect(jsonPath("$.quantity").value(5))
                .andExpect(jsonPath("$.description").value("Kleine Kiste"))
                .andReturn();
        var variantId = UUID.fromString(JsonPath.read(variantCreated.getResponse().getContentAsString(), "$.id"));
        var variantUpdatedAt = (String) JsonPath.read(variantCreated.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(post("/api/v1/admin/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantBody(productId, "Gross", null, null, "CHF 40.00", null)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/admin/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("productId", productId.toString())
                        .param("search", "klein"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(variantId.toString()));
        mvc.perform(get("/api/v1/admin/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("productId", productId.toString())
                        .param("sort", "name,asc")
                        .param("size", "1")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Klein"))
                .andExpect(jsonPath("$.page.totalElements").value(2));
        mvc.perform(get("/api/v1/admin/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("productId", productId.toString())
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(get("/api/v1/public/zelglihof/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants.length()").value(2));

        mvc.perform(put("/api/v1/admin/zelglihof/product-variants/" + variantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantUpdateBody(offSeasonId, "Klein", "Kleine Kiste", imageId, "CHF 20.00", 5,
                                variantUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        var updatedVariant = mvc.perform(put("/api/v1/admin/zelglihof/product-variants/" + variantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantUpdateBody(productId, "Klein Plus", "Kleine Kiste", imageId, "CHF 22.00", 4,
                                variantUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Klein Plus"))
                .andExpect(jsonPath("$.quantity").value(4))
                .andReturn();
        var variantUpdatedAt2 = (String) JsonPath.read(updatedVariant.getResponse().getContentAsString(), "$.updatedAt");
        assertThat(variantUpdatedAt2).isNotEqualTo(variantUpdatedAt);
        mvc.perform(put("/api/v1/admin/zelglihof/product-variants/" + variantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantUpdateBody(productId, "Stale", null, null, "CHF 1.00", 1, variantUpdatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        mvc.perform(post("/api/v1/admin/zelglihof/product-variants/" + variantId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(archiveBody(now.minusDays(1).toString())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        var archivedVariant = mvc.perform(post("/api/v1/admin/zelglihof/product-variants/" + variantId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(archiveBody(variantUpdatedAt2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archivedAt").isNotEmpty())
                .andExpect(jsonPath("$.archivedBy").value("manager"))
                .andReturn();
        var archivedVariantUpdatedAt =
                (String) JsonPath.read(archivedVariant.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(post("/api/v1/admin/zelglihof/product-variants/" + variantId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(archiveBody(archivedVariantUpdatedAt)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(get("/api/v1/public/zelglihof/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants.length()").value(1))
                .andExpect(jsonPath("$.variants[0].name").value("Gross"));

        mvc.perform(delete("/api/v1/admin/zelglihof/product-variants/" + variantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM zelglihof.product_variant", Integer.class))
                .isEqualTo(2);

        mvc.perform(post("/api/v1/admin/zelglihof/products/" + productId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(archiveBody(now.minusDays(1).toString())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        var archivedProduct = mvc.perform(post("/api/v1/admin/zelglihof/products/" + productId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(archiveBody(productUpdatedAt2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archivedAt").isNotEmpty())
                .andExpect(jsonPath("$.archivedBy").value("manager"))
                .andReturn();
        var archivedProductUpdatedAt =
                (String) JsonPath.read(archivedProduct.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(post("/api/v1/admin/zelglihof/products/" + productId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(archiveBody(archivedProductUpdatedAt)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(get("/api/v1/public/zelglihof/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));
        mvc.perform(get("/api/v1/public/zelglihof/products/" + productId))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/admin/zelglihof/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM zelglihof.product WHERE id = ?", Integer.class, productId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM zelglihof.product_variant", Integer.class))
                .isEqualTo(2);

        mvc.perform(get("/api/v1/admin/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "hofkiste"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].archivedBy").value("manager"));
        mvc.perform(get("/api/v1/admin/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "name,asc")
                        .param("size", "2")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(3));
        mvc.perform(get("/api/v1/admin/zelglihof/products/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(get("/api/v1/admin/zelglihof/product-variants/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
    }

    @Test
    void productReservationStatusCancelRestoresStockOnceAndListFilters() throws Exception {
        var token = token("manager", "zelglihof.manage");
        var now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        var product1 = insertProduct("Hofkiste", true, true);
        var product2 = insertProduct("Saisonkiste", true, true);
        var variant1 = insertVariant(product1, "Klein", 5);
        var variant2 = insertVariant(product2, "Unbegrenzt", null);
        var reservation1 = insertReservation(product1, variant1, "Hofkiste", "Klein", 5, "Anna Muster",
                "new", 2, now.minusMinutes(3), now.minusMinutes(3));
        var reservation2 = insertReservation(product2, variant2, "Saisonkiste", "Unbegrenzt", null, "Beat Beispiel",
                "in-progress", 1, now.minusMinutes(2), now.minusMinutes(2));
        var reservation3 = insertReservation(product1, variant1, "Hofkiste", "Klein", 5, "Clara Beispiel",
                "new", 1, now.minusMinutes(1), now.minusMinutes(1));

        mvc.perform(get("/api/v1/admin/zelglihof/product-reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3));
        mvc.perform(get("/api/v1/admin/zelglihof/product-reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(reservation1.toString()));
        mvc.perform(get("/api/v1/admin/zelglihof/product-reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("productId", product1.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));
        mvc.perform(get("/api/v1/admin/zelglihof/product-reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "name,asc")
                        .param("size", "2")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Clara Beispiel"))
                .andExpect(jsonPath("$.page.totalElements").value(3));
        mvc.perform(get("/api/v1/admin/zelglihof/product-reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("productId", "bad"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/admin/zelglihof/product-reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/admin/zelglihof/product-reservations/" + reservation1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productName").value("Hofkiste"))
                .andExpect(jsonPath("$.status").value("new"))
                .andExpect(jsonPath("$.stockRestored").value(false))
                .andExpect(jsonPath("$.cancelledAt").doesNotExist());
        mvc.perform(get("/api/v1/admin/zelglihof/product-reservations/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        var reservation1Token = reservationUpdatedAt(reservation1);
        var reservation3Token = reservationUpdatedAt(reservation3);

        mvc.perform(put("/api/v1/admin/zelglihof/product-reservations/" + reservation3)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("cancelled", reservation3Token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(put("/api/v1/admin/zelglihof/product-reservations/" + reservation3)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("bogus", reservation3Token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        var statusUpdated = mvc.perform(put("/api/v1/admin/zelglihof/product-reservations/" + reservation3)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("in-progress", reservation3Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("in-progress"))
                .andReturn();
        var reservation3Token2 =
                (String) JsonPath.read(statusUpdated.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(put("/api/v1/admin/zelglihof/product-reservations/" + reservation3)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("completed", reservation3Token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        var statusCompleted = mvc.perform(put("/api/v1/admin/zelglihof/product-reservations/" + reservation3)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("completed", reservation3Token2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("completed"))
                .andReturn();
        var reservation3Token3 =
                (String) JsonPath.read(statusCompleted.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(post("/api/v1/admin/zelglihof/product-reservations/" + reservation3 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation3Token3, "Too late")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        assertThat(jdbc.queryForObject(
                "SELECT quantity FROM zelglihof.product_variant WHERE id = ?", Integer.class, variant1)).isEqualTo(5);
        mvc.perform(put("/api/v1/admin/zelglihof/product-reservations/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("completed", reservation3Token3)))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/v1/admin/zelglihof/product-reservations/" + reservation1 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(now.minusDays(1).toString(), "Stale")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(post("/api/v1/admin/zelglihof/product-reservations/" + reservation1 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation1Token, "x".repeat(501))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var cancelled = mvc.perform(post("/api/v1/admin/zelglihof/product-reservations/" + reservation1 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation1Token, "Nicht abgeholt")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("cancelled"))
                .andExpect(jsonPath("$.cancelledBy").value("manager"))
                .andExpect(jsonPath("$.cancellationReason").value("Nicht abgeholt"))
                .andExpect(jsonPath("$.stockRestored").value(true))
                .andExpect(jsonPath("$.cancelledAt").isNotEmpty())
                .andReturn();
        var reservation1CancelToken =
                (String) JsonPath.read(cancelled.getResponse().getContentAsString(), "$.updatedAt");
        assertThat(reservation1CancelToken).isNotEqualTo(reservation1Token);
        assertThat(jdbc.queryForObject(
                "SELECT quantity FROM zelglihof.product_variant WHERE id = ?", Integer.class, variant1)).isEqualTo(7);
        var cancelledRow = jdbc.queryForMap("""
                SELECT status, cancelled_at, cancelled_by, cancellation_reason, stock_restored
                FROM zelglihof.product_reservation WHERE id = ?
                """, reservation1);
        assertThat(cancelledRow.get("status")).isEqualTo("cancelled");
        assertThat(cancelledRow.get("cancelled_at")).isNotNull();
        assertThat(cancelledRow.get("cancelled_by")).isEqualTo("manager");
        assertThat(cancelledRow.get("cancellation_reason")).isEqualTo("Nicht abgeholt");
        assertThat(cancelledRow.get("stock_restored")).isEqualTo(true);
        mvc.perform(get("/api/v1/public/zelglihof/products/" + product1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants[0].quantity").value(7))
                .andExpect(jsonPath("$.variants[0].stock.remaining").value(7));

        mvc.perform(post("/api/v1/admin/zelglihof/product-reservations/" + reservation1 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation1CancelToken, "Again")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(post("/api/v1/admin/zelglihof/product-reservations/" + reservation1 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation1Token, "Stale again")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        assertThat(jdbc.queryForObject(
                "SELECT quantity FROM zelglihof.product_variant WHERE id = ?", Integer.class, variant1)).isEqualTo(7);
        mvc.perform(put("/api/v1/admin/zelglihof/product-reservations/" + reservation1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("completed", reservation1CancelToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));

        var reservation2Token = reservationUpdatedAt(reservation2);
        mvc.perform(post("/api/v1/admin/zelglihof/product-reservations/" + reservation2 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation2Token, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("cancelled"))
                .andExpect(jsonPath("$.stockRestored").value(false))
                .andExpect(jsonPath("$.cancellationReason").doesNotExist());
        assertThat(jdbc.queryForObject(
                "SELECT quantity FROM zelglihof.product_variant WHERE id = ?", Integer.class, variant2)).isNull();

        mvc.perform(post("/api/v1/admin/zelglihof/product-reservations/" + UUID.randomUUID() + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation1CancelToken, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/admin/zelglihof/product-reservations/" + reservation1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM zelglihof.product_reservation", Integer.class))
                .isEqualTo(3);
    }

    @Test
    void inquiryListUpdateConflictValidationAndDelete() throws Exception {
        var token = token("manager", "zelglihof.manage");
        var now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        var first = insertInquiry("Anna Muster", "anna@example.test", "hofladen", "new", now.minusMinutes(3));
        var second = insertInquiry("Beat Beispiel", null, "hof", "in-progress", now.minusMinutes(2));
        var third = insertInquiry("Clara Beispiel", "clara@example.test", "other", "new", now.minusMinutes(1));

        mvc.perform(get("/api/v1/admin/zelglihof/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3));
        mvc.perform(get("/api/v1/admin/zelglihof/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(first.toString()));
        mvc.perform(get("/api/v1/admin/zelglihof/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "name,asc")
                        .param("size", "2")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Clara Beispiel"))
                .andExpect(jsonPath("$.page.totalElements").value(3));
        mvc.perform(get("/api/v1/admin/zelglihof/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/admin/zelglihof/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("page", "-1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/admin/zelglihof/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("size", "101"))
                .andExpect(status().isBadRequest());

        var fetched = mvc.perform(get("/api/v1/admin/zelglihof/inquiries/" + first)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value("hofladen"))
                .andExpect(jsonPath("$.phone").value("+41 79 123 45 67"))
                .andExpect(jsonPath("$.submissionId").isNotEmpty())
                .andReturn();
        var firstUpdatedAt = (String) JsonPath.read(fetched.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(get("/api/v1/admin/zelglihof/inquiries/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        mvc.perform(put("/api/v1/admin/zelglihof/inquiries/" + first)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("bogus", firstUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        var updated = mvc.perform(put("/api/v1/admin/zelglihof/inquiries/" + first)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("completed", firstUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("completed"))
                .andReturn();
        var firstUpdatedAt2 = (String) JsonPath.read(updated.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(put("/api/v1/admin/zelglihof/inquiries/" + first)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("in-progress", firstUpdatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        assertThat(firstUpdatedAt2).isNotEqualTo(firstUpdatedAt);
        mvc.perform(put("/api/v1/admin/zelglihof/inquiries/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("completed", firstUpdatedAt2)))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/v1/admin/zelglihof/inquiries/" + second)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/admin/zelglihof/inquiries/" + second)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/admin/zelglihof/inquiries/" + second)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM zelglihof.inquiry", Integer.class)).isEqualTo(2);
        assertThat(third).isNotNull();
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

    private UUID insertProduct(String name, boolean visible, boolean reservable) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        jdbc.update("""
                INSERT INTO zelglihof.product (
                    id, name, description, body, visible, reservable, created_at, updated_at
                )
                VALUES (?, ?, 'Beschreibung', 'Inhalt', ?, ?, ?, ?)
                """, id, name, visible, reservable, now, now);
        return id;
    }

    private UUID insertVariant(UUID productId, String name, Integer quantity) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        jdbc.update("""
                INSERT INTO zelglihof.product_variant (
                    id, product_id, name, description, price, quantity, created_at, updated_at
                )
                VALUES (?, ?, ?, 'Variante', 'CHF 20.00', ?, ?, ?)
                """, id, productId, name, quantity, now, now);
        return id;
    }

    private UUID insertReservation(UUID productId,
                                   UUID variantId,
                                   String productName,
                                   String variantName,
                                   Integer variantQuantity,
                                   String name,
                                   String status,
                                   int quantity,
                                   OffsetDateTime createdAt,
                                   OffsetDateTime updatedAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO zelglihof.product_reservation (
                    id, product_id, product_variant_id, product_name, variant_name, variant_description,
                    variant_quantity, variant_price, name, phone, email, quantity, note, status,
                    submission_id, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, 'Variante', ?, 'CHF 20.00', ?, '+41 79 123 45 67', ?, ?, 'Ablage', ?, ?, ?, ?)
                """,
                id, productId, variantId, productName, variantName, variantQuantity, name,
                name.toLowerCase().replace(" ", ".") + "@example.test", quantity, status,
                UUID.randomUUID(), createdAt, updatedAt);
        return id;
    }

    private String reservationUpdatedAt(UUID id) {
        var value = jdbc.queryForObject(
                "SELECT updated_at FROM zelglihof.product_reservation WHERE id = ?", OffsetDateTime.class, id);
        return value == null ? null : value.toString();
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

    private static String promotionBody(String title,
                                        String description,
                                        String link,
                                        UUID imageId,
                                        String startsAt,
                                        String endsAt) {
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

    private static String promotionUpdateBody(String title,
                                              String description,
                                              String link,
                                              UUID imageId,
                                              String startsAt,
                                              String endsAt,
                                              String updatedAt) {
        return "{\"values\":" + promotionBody(title, description, link, imageId, startsAt, endsAt)
                + ",\"updatedAt\":" + jsonString(updatedAt) + "}";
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

    private static String productBody(String name,
                                      String description,
                                      String body,
                                      UUID imageId,
                                      boolean visible,
                                      boolean reservable,
                                      String startsAt,
                                      String endsAt) {
        return """
                {
                  "name": %s,
                  "description": "%s",
                  "body": "%s",
                  "imageId": %s,
                  "visible": %s,
                  "reservable": %s,
                  "startsAt": %s,
                  "endsAt": %s
                }
                """.formatted(jsonString(name), description, body, jsonString(imageId), visible, reservable,
                jsonString(startsAt), jsonString(endsAt));
    }

    private static String productUpdateBody(String name,
                                            String description,
                                            String body,
                                            UUID imageId,
                                            boolean visible,
                                            boolean reservable,
                                            String startsAt,
                                            String endsAt,
                                            String updatedAt) {
        return "{\"values\":" + productBody(name, description, body, imageId, visible, reservable, startsAt, endsAt)
                + ",\"updatedAt\":" + jsonString(updatedAt) + "}";
    }

    private static String variantBody(UUID productId,
                                      String name,
                                      String description,
                                      UUID imageId,
                                      String price,
                                      Integer quantity) {
        return """
                {
                  "productId": "%s",
                  "name": "%s",
                  "description": %s,
                  "imageId": %s,
                  "price": "%s",
                  "quantity": %s
                }
                """.formatted(productId, name, jsonString(description), jsonString(imageId), price,
                quantity == null ? "null" : quantity.toString());
    }

    private static String variantUpdateBody(UUID productId,
                                            String name,
                                            String description,
                                            UUID imageId,
                                            String price,
                                            Integer quantity,
                                            String updatedAt) {
        return "{\"values\":" + variantBody(productId, name, description, imageId, price, quantity)
                + ",\"updatedAt\":" + jsonString(updatedAt) + "}";
    }

    private static String archiveBody(String updatedAt) {
        return "{\"updatedAt\":" + jsonString(updatedAt) + "}";
    }

    private static String reservationUpdateBody(String status, String updatedAt) {
        return "{\"values\":{\"status\":\"" + status + "\"},\"updatedAt\":" + jsonString(updatedAt) + "}";
    }

    private static String cancelBody(String updatedAt, String reason) {
        return "{\"updatedAt\":" + jsonString(updatedAt) + ",\"reason\":" + jsonString(reason) + "}";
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
